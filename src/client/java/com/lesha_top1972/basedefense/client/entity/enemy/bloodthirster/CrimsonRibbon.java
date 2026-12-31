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
        BloodthirsterModel model = getContextModel();
        MatrixStack hand = new MatrixStack();
        for (ModelPart part : model.handChain(0)) part.rotate(hand);
        var track = model.weaponTrack(0);
        hand.translate(track.handX / 16f, track.handY / 16f, track.handZ / 16f);
        var p = hand.peek().getPositionMatrix().getTranslation(new Vector3f());
        float scale = BloodthirsterEntity.MODEL_SCALE;
        Vec3d grip = new Vec3d(p.x * scale, (1.501-p.y)*scale, p.z * scale);
        stack.push();
        stack.translate(0,1.501,0);
        stack.scale(1/scale,-1/scale,1/scale);
        Mesh mesh = new Mesh(stack.peek().getPositionMatrix(), buffers.getBuffer(LAYER));
        for (Cut cut : move.cuts) {
            if (t >= cut.start()-11 && t < cut.start()) mesh.warning(cut, t);
            if (t >= cut.start()-1 && t < cut.end()+6) mesh.trail(move, cut, t);
        }
        if (move != CLEAVE && move != SCISSORS) mesh.chain(grip, move, t);
        stack.pop();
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
        if (move == SCISSORS) return cut.from() < 0 ? 2.76-2.35*u : .44+2.35*u;
        if (move == FLOURISH && !cut.line()) return 2.25-1.66*u;
        if (move == RETURN) return .48;
        if (move == CLEAVE) return 3.45 - 3.15*u;
        if (cut.line()) return move == NEEDLE && cut.start() < 22 ? .56 : 1.22;
        if (move == REVEL || move == BANQUET) return 1.35 + .72*Math.sin(Math.PI*2*u);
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
            double tail = Math.max(0,u-(move == REVEL || move == BANQUET ? .51 : .8)*life);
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
            for (int i=1;i<=48;i++) {
                double f = i/48.0, phase = f*5.5;
                Vec3d loop = new Vec3d(-3.45*Math.sin(phase),1.3*(1-Math.cos(phase))+f*1.8,
                        -2.6*(1-Math.cos(phase))+.44*Math.sin(t*.31+phase));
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
                    for (int sign : new int[]{-1,1}) {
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
