package com.lesha_top1972.basedefense.client.entity.enemy.bloodthirster;

import com.lesha_top1972.basedefense.entity.enemy.bloodthirster.BloodthirsterEntity;
import com.lesha_top1972.basedefense.entity.enemy.bloodthirster.CrimsonDance;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.feature.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.lesha_top1972.basedefense.entity.enemy.bloodthirster.CrimsonDance.*;

/** В локальных блоках босса: +X влево, -Z вперёд. Начало плети закреплено на кисти. */
final class CrimsonRibbon extends FeatureRenderer<BloodthirsterEntity, BloodthirsterModel> {
    static final RenderLayer LAYER = RenderLayer.getEntityTranslucent(new Identifier("minecraft","textures/misc/white.png"));
    private static final Vec3d UP = new Vec3d(0,1,0);
    private static final int WINE = 0x510619, RED = 0xda123b, EDGE = 0xffc3b6;

    CrimsonRibbon(BloodthirsterRenderer owner) { super(owner); }

    @Override
    public void render(MatrixStack stack, VertexConsumerProvider buffers, int light, BloodthirsterEntity entity,
                       float limb, float amount, float delta, float age, float yaw, float pitch) {
        CrimsonDance move = entity.dance();
        if (move == null || !entity.isAlive()) return;
        double t = entity.danceTick(delta);
        if (t >= move.length) return;
        float scale = BloodthirsterEntity.MODEL_SCALE;
        boolean swords = move==CLEAVE || move==SCISSORS;
        boolean drawing = false;
        stack.push();
        stack.translate(0,1.501,0);
        stack.scale(1/scale,-1/scale,1/scale);
        Mesh mesh = new Mesh(stack.peek().getPositionMatrix(), buffers.getBuffer(LAYER));
        for (Cut cut : move.cuts) {
            if (t >= cut.start()-11 && t < cut.start()) mesh.warning(cut, t);
            if (swords) drawing |= t>=cut.start()-2 && t<=cut.end()+1;
            else if (t >= cut.start()-1 && t < cut.end()+6) mesh.trail(move, cut, t);
        }
        if (swords) {
            blade(mesh,entity,0,t,delta,drawing);
            blade(mesh,entity,1,t,delta,drawing);
        } else mesh.chain(grip(getContextModel(),0),move,t);
        stack.pop();
    }

    // Снимки хранятся в координатах мира. Отдельная история для каждого босса и каждой руки.
    private record Edge(double tick, Vec3d base, Vec3d tip) {}
    private record Pair(java.util.ArrayDeque<Edge> right, java.util.ArrayDeque<Edge> left) {
        Pair() { this(new java.util.ArrayDeque<>(), new java.util.ArrayDeque<>()); }
    }
    private final java.util.Map<BloodthirsterEntity,Pair> trails = new java.util.WeakHashMap<>();

    private static Vec3d grip(BloodthirsterModel model, int slot) {
        MatrixStack hand = new MatrixStack();
        for (ModelPart part : model.handChain(slot)) part.rotate(hand);
        var track = model.weaponTrack(slot);
        hand.translate(track.handX / 16f, track.handY / 16f, track.handZ / 16f);
        var p = hand.peek().getPositionMatrix().getTranslation(new Vector3f());
        return new Vec3d(p.x,1.501-p.y,p.z).multiply(BloodthirsterEntity.MODEL_SCALE);
    }

    // Преобразование между локальными осями модели и миром симметрично.
    private static Vec3d axes(Vec3d v, double cos, double sin) {
        return new Vec3d(v.x*cos+v.z*sin,v.y,v.x*sin-v.z*cos);
    }

    private void blade(Mesh mesh, BloodthirsterEntity boss, int slot, double t, float delta, boolean drawing) {
        var pair=trails.computeIfAbsent(boss,key->new Pair());
        var samples=slot==0 ? pair.right : pair.left;
        var model=getContextModel();
        double yaw=Math.toRadians(boss.combatYaw(boss.bodyYaw));
        double cos=Math.cos(yaw), sin=Math.sin(yaw);
        Vec3d origin=boss.getLerpedPos(delta);
        Vec3d start=origin.add(axes(grip(model,slot),cos,sin));
        float length=34.4f/16*BloodthirsterEntity.MODEL_SCALE*model.weaponScale(slot);
        var point=new Vector3f(0,0,-length).rotate(model.weaponRotation(slot));
        Vec3d end=start.add(axes(new Vec3d(point.x,-point.y,point.z),cos,sin));
        Edge newest=samples.peekLast();
        if (newest!=null && (t<newest.tick || t-newest.tick>2 || newest.base.squaredDistanceTo(start)>16)) {
            samples.clear();
            newest=null;
        }
        if (drawing && (newest==null || t-newest.tick>=.09)) samples.addLast(new Edge(t,start,end));
        while (!samples.isEmpty() && (t-samples.peekFirst().tick>3.6 || samples.size()>40)) samples.removeFirst();
        Vec3d oldBase=null, oldTip=null;
        for (Edge e:samples) {
            Vec3d base=axes(e.base.subtract(origin),cos,sin);
            Vec3d tip=axes(e.tip.subtract(origin),cos,sin);
            if (oldTip!=null && oldTip.squaredDistanceTo(tip)>.0001) {
                double life=1-(t-e.tick)/3.6;
                int a=(int)(220*life*life);
                mesh.quad(oldBase.lerp(oldTip,.32),base.lerp(tip,.32),tip,oldTip,WINE,a/2);
                mesh.quad(oldBase.lerp(oldTip,.72),base.lerp(tip,.72),tip,oldTip,RED,a);
                mesh.quad(oldBase.lerp(oldTip,.976),base.lerp(tip,.976),tip,oldTip,EDGE,a);
                mesh.quad(oldBase.lerp(oldTip,.58),base.lerp(tip,.58),base.lerp(tip,.6),oldBase.lerp(oldTip,.6),RED,a);
            }
            oldBase=base;
            oldTip=tip;
        }
    }

    private static double smooth(double u) {
        u = Math.min(1, Math.max(0,u));
        return u*u*(3-2*u);
    }

    private static Vec3d polar(double angle, double r, double h) {
        double a = Math.toRadians(angle);
        return new Vec3d(r*Math.sin(a), h, -r*Math.cos(a));
    }

    private static double height(CrimsonDance move, Cut cut, double u) {
        if (move == FLOURISH && !cut.line()) return 2.25-1.66*u;
        if (move == RETURN) return .48;
        if (cut.line()) return move == NEEDLE && cut.start() < 22 ? .56 : 1.22;
        if (move == REVEL) return 1.35 + .72*Math.sin(Math.PI*2*u);
        return cut.from() < 0 ? 1.64-u : 2.9-2.1*u;
    }

    record Mesh(Matrix4f matrix, VertexConsumer out) {
        private void vertex(Vec3d p, int col, int a) {
            out.vertex(matrix,(float)p.x,(float)p.y,(float)p.z)
                    .color(col>>16,(col>>8)&255,col&255,a).texture(.5f,.5f)
                    .overlay(OverlayTexture.DEFAULT_UV).light(0xf000f0).normal(0,1,0).next();
        }

        void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color, int alpha) {
            vertex(a,color,alpha); vertex(b,color,alpha); vertex(c,color,alpha); vertex(d,color,alpha);
        }

        void strip(Vec3d a, Vec3d b, Vec3d width, int color, int alpha) {
            quad(a.subtract(width),a.add(width),b.add(width),b.subtract(width),color,alpha);
        }

        void warning(Cut c, double t) {
            int alpha = (int)(190*smooth((t-c.start()+11)/6));
            if (c.line()) {
                for (double x : new double[]{-.72,.72})
                    strip(new Vec3d(x,.075,-.8),new Vec3d(x,.075,-c.reach()),new Vec3d(.035,0,0),RED,alpha);
            } else {
                for (int k=0;k<36;k++) {
                    double a = c.from()+(c.to()-c.from())*k/36;
                    double b = a+(c.to()-c.from())*.024;
                    quad(polar(a,c.reach(),.074),polar(b,c.reach(),.074),
                            polar(b,c.reach()-.11,.074),polar(a,c.reach()-.11,.074),RED,alpha);
                }
            }
        }

        void trail(CrimsonDance move, Cut c, double t) {
            double life = 1-smooth((t-c.end())/6);
            double u = Math.min(1,(t-c.start()+1)/(c.end()-c.start()+1));
            if (c.line()) {
                double h = height(move,c,u);
                Vec3d end = new Vec3d(0,h,-c.reach());
                Vec3d start = new Vec3d(0,2.75,-.45);
                for (int i=-1;i<=1;i++) {
                    Vec3d mid = start.lerp(end,.68).add(i*.26, i*.16,0);
                    Vec3d w = UP.multiply(i==0?.26:.048);
                    quad(start,mid.add(w),end,mid.subtract(w),i==0?RED:WINE,(int)(240*life));
                }
                strip(start,end,UP.multiply(.04),EDGE,(int)(255*life));
                return;
            }
            double tail = Math.max(0,u-(move == REVEL ? .51 : .8)*life);
            for (int i=0;i<38;i++) {
                double f = i/38.0;
                double v = tail + f*(u-tail), w = v+(u-tail)/38;
                double a = c.from()+(c.to()-c.from())*v, b = c.from()+(c.to()-c.from())*w;
                double y = height(move,c,v), z = height(move,c,w);
                int alpha = (int)(230*life*Math.sqrt(f));
                for (int j=0;j<3;j++) {
                    double r = c.reach()-(j==0 ? 0 : j==1 ? .32 : 1.04);
                    double width = (j==0 ? .046 : j==1 ? .32 : .12)*f;
                    Vec3d start = polar(a,r,y), end = polar(b,r,z);
                    strip(start,end,UP.multiply(width),j==0 ? EDGE : j==1 ? RED : WINE,alpha);
                    if (j==1) quad(start,end,polar(b,r-1.8*f,z-.05),polar(a,r-1.8*f,y-.05),RED,alpha/2);
                }
                if (i%4==1) {
                    Vec3d start = polar(a,c.reach()-.6,y+.4+f*.65);
                    strip(start,start.add(polar(a+90,.45,.14)),UP.multiply(.065),RED,alpha);
                }
            }
        }

        // Разомкнутая петля над плечами переходит в натянутую секцию, потом собирается обратно.
        void chain(Vec3d grip, CrimsonDance move, double t) {
            double size = smooth(t/9)*(1-smooth((t-move.cuts[move.cuts.length-1].end()-1)/10));
            if (size < .01) return;
            Cut active = move.cuts[0];
            for (Cut c : move.cuts) if (t >= c.start()-5) active = c;
            double taut = smooth((t-active.start()+6)/5)*(1-smooth((t-active.end())/5));
            // Между уколом и возвратом плеть остаётся вытянутой и описывает боковую дугу.
            double carry = move == FLOURISH && t > 26 && t < 39 ? smooth((t-26)/13) : 0;
            if (carry > 0) taut = 1;
            double u = Math.max(0,Math.min(1,(t-active.start()+1)/(active.end()-active.start()+1)));
            Vec3d last = grip;
            double twist = .39*Math.sin(t*.27);
            for (int i=1;i<=48;i++) {
                double f = i/48.0, phase = f*(5.5+twist);
                Vec3d loop = new Vec3d(-3.45*Math.sin(phase),1.3*(1-Math.cos(phase))+f*1.8,
                        -2.6*(1-Math.cos(phase))+.44*Math.sin(t*.31+phase));
                loop=loop.rotateZ((float)(twist*.5+f*.23*Math.sin(t*.35-f*4)));
                double angle = active.angle(t-(1-f)*1.4);
                Vec3d tip = polar(angle,active.reach(),height(move,active,u));
                if (carry > 0) tip = polar(42*carry,16-2*carry,1.22+1.03*carry);
                Vec3d line = tip.subtract(grip).multiply(f).add(0,-.25*Math.sin(f*Math.PI),0);
                Vec3d next = grip.add(loop.lerp(line,taut).multiply(size));
                Vec3d dir = next.subtract(last).normalize();
                Vec3d across = dir.crossProduct(UP).normalize();
                Vec3d normal = across.crossProduct(dir);
                strip(last,next,normal.multiply(.105*size),WINE,255);
                strip(last,next,across.multiply(.085*size),RED,255);
                strip(last,next,normal.multiply(.034*size),RED,255);
                if (i%3==0) {
                    double roll = t*.24+i*.38;
                    Vec3d wing = normal.multiply(Math.cos(roll)).add(across.multiply(Math.sin(roll))).multiply(.43*size);
                    for (int sign=-1;sign<=1;sign+=2) {
                        Vec3d root = next.add(wing.multiply(.12*sign));
                        Vec3d crown = next.add(wing.multiply(sign));
                        Vec3d point = next.add(wing.multiply(.66*sign));
                        Vec3d v = dir.multiply(.255*size);
                        quad(root,point.subtract(v),crown,point.add(v),0xc99a97,255);
                        quad(point.subtract(v),crown,point.add(v),point.add(wing.multiply(.15*sign)),EDGE,255);
                    }
                }
                last = next;
            }
        }
    }
}
