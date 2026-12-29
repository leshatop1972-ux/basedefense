package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.skill.Severance;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayDeque;
import java.util.HashMap;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector3f;

/** The wake spans the actual step. Interrupts cannot spawn predicted hits. */
final class SeveranceFx {
    private static final Identifier WHITE=new Identifier("basedefense","textures/fx/skill_white.png");
    private static final ArrayDeque<Mark> marks=new ArrayDeque<>();
    private static ClientWorld world;
    record Mark(int stage,Vec3d a,Vec3d b,float height,float birth,int seed) {}
    private static Vec3d point(PacketByteBuf b){return new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());}

    private record Edge(float time,Vec3d heel,Vec3d tip) {}
    private static final HashMap<Integer,ArrayDeque<Edge>> ribbons=new HashMap<>();
    private static void bind(ClientWorld w){
        if(world!=w){marks.clear();ribbons.clear();world=w;}
    }

    // Match the model transform in LivingEntityRenderer. Sample in world coordinates
    // before the player turns, so the previous edge cannot rotate with the new pose.
    static void sample(PlayerEntity p,KatanaClient.State state,float sc,float age){
        if(p.isInvisible() || !((age>=16.6f && age<=21) || (age>=47 && age<=52))) return;
        var client=MinecraftClient.getInstance();
        if(client.world==null || client.world!=p.getWorld())return;
        bind(client.world);
        var path=ribbons.computeIfAbsent(p.getId(),id->new ArrayDeque<>());
        float now=KatanaClient.now(), delta=client.getTickDelta();
        var prev=path.peekLast();
        if(prev!=null && now-prev.time<.075f)return;
        float angle=-MathHelper.lerpAngleDegrees(delta,p.prevHeadYaw,p.headYaw)*KatanaMotion.DEG;
        Vec3d origin=p.getLerpedPos(delta);
        var anim=KatanaClient.anim();
        Vec3d heel=worldPoint(state,anim.trailBase,sc,origin,angle);
        Vec3d tip=worldPoint(state,anim.trailTip,sc,origin,angle);
        if(prev!=null && (now-prev.time>1.75 || prev.heel.squaredDistanceTo(heel)>64))path.clear();
        path.addLast(new Edge(now,heel,tip));
    }

    private static Vec3d worldPoint(KatanaClient.State st,float[] point,float sc,Vec3d origin,float angle){
        Vector3f v=st.katana.q.transform(new Vector3f(point[0]*1.28f,point[1],0).mul(sc)).add(st.katana.p);
        return origin.add(new Vec3d(v.x,1.501-v.y,-v.z).rotateY(angle));
    }

    private static void blades(Brush brush,Vec3d eye,float now){
        for(var it=ribbons.values().iterator();it.hasNext();){
            var path=it.next();
            while(!path.isEmpty() && now-path.getFirst().time>3.6f)path.removeFirst();
            if(path.isEmpty()){it.remove();continue;}
            Vec3d base=null,tip=null;
            for(Edge edge:path){
                Vec3d a=edge.heel.subtract(eye),b=edge.tip.subtract(eye);
                if(base!=null){
                    double f=Math.pow(1-(now-edge.time)/3.6,1.6);
                    brush.quad(base.lerp(tip,.18),a.lerp(b,.18),b,tip,.61*f,0x31130b);
                    brush.quad(base.lerp(tip,.72),a.lerp(b,.72),b,tip,.87*f,0xd34e0e);
                    brush.quad(base.lerp(tip,.953),a.lerp(b,.953),b,tip,f,0xffd18a);
                }
                base=a;tip=b;
            }
        }
    }

    static void init(){
        ClientPlayNetworking.registerGlobalReceiver(Severance.FX,(client,handler,b,sender)->{
            int actor=b.readInt(), stage=b.readByte();
            float height=b.readFloat();
            Vec3d from=point(b),to=point(b);
            client.execute(()->{
                if(client.getNetworkHandler()!=handler || client.world==null || stage< -2 || stage>9)return;
                bind(client.world);
                if(marks.size()>=48)marks.removeFirst();
                marks.add(new Mark(stage,from,to,height,KatanaClient.now(),actor*31+stage));
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->bind(null));
        WorldRenderEvents.AFTER_ENTITIES.register(SeveranceFx::draw);
    }

    private static void draw(WorldRenderContext ctx){
        if(world!=ctx.world() || (marks.isEmpty() && ribbons.isEmpty()) || ctx.consumers()==null)return;
        float now=KatanaClient.now();
        Vec3d eye=ctx.camera().getPos();
        var brush=new RenderBrush(ctx.matrixStack(),ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(WHITE)));
        blades(brush,eye,now);
        for(var it=marks.iterator();it.hasNext();){
            Mark m=it.next();
            double t=Math.max(0,now-m.birth);
            if(t>=Brush.life(m.stage)){it.remove();continue;}
            if(eye.squaredDistanceTo(m.b)<=48*48)brush.draw(m,eye,t);
        }
    }

    private record RenderBrush(MatrixStack matrices,VertexConsumer vertices) implements Brush {
        void vertex(Vec3d p,int rgb,int alpha){
            var e=matrices.peek();
            vertices.vertex(e.getPositionMatrix(),(float)p.x,(float)p.y,(float)p.z)
                    .color(rgb>>16,(rgb>>8)&255,rgb&255,alpha).texture(.5f,.5f)
                    .overlay(OverlayTexture.DEFAULT_UV).light(0xf000f0).normal(e.getNormalMatrix(),0,1,0).next();
        }
        public void quad(Vec3d a,Vec3d b,Vec3d c,Vec3d d,double alpha,int rgb){
            int opacity=(int)(255*Math.min(1,alpha));
            if(opacity<4)return;
            vertex(a,rgb,opacity);vertex(b,rgb,opacity);vertex(c,rgb,opacity);vertex(d,rgb,opacity);
        }
    }

    /** Both the live renderer and offline studio consume these exact world-space quads. */
    interface Brush {
        void quad(Vec3d a,Vec3d b,Vec3d c,Vec3d d,double alpha,int rgb);
        double[] TILT={.52,-.96,.13,1.22,-.36,-.73,.94,-.21,-1.15,.08};
        Vec3d UP=new Vec3d(0,1,0);

        static double life(int stage){return stage==9?22:stage<0?11:13;}
        default void draw(Mark m,Vec3d eye,double t){
            boolean dash=m.stage<0,end=m.stage==9;
            double life=life(m.stage);
            Vec3d dir=dash?m.b.subtract(m.a).normalize():m.a;
            Vec3d side=dir.crossProduct(UP).normalize();
            double scale=Math.max(.74,Math.min(1.55,m.height*.54));
            double fade=1-t/life;
            if(dash){
                double half=m.a.distanceTo(m.b)*.5;
                Vec3d mid=m.a.add(m.b).multiply(.5).subtract(eye);
                boolean back=m.stage==-2;
                // The initial jet climbs with the edge. The return fans down to the boots.
                Vec3d axis=dir.add(0,(back?-.55:.62)/(half+.8),0);
                Vec3d wake=mid.add(0,1.04,0);
                cut(wake,axis,UP,side,half+1.35,(back?1:-1)*.54,.54*fade,fade);
                for(int j=0;j<9;j++){
                    double n=(j-4)*.19;
                    Vec3d at=wake.add(side.multiply(n)).add(0,n*(1+t*.08),0);
                    line(at,axis,UP,(half+.95)*(1+.21*Math.sin(j*31)),(.016+.022*(j%3))*fade,
                            fade,j%3==0?0x29110d:0xffad46);
                }
                for(int j=-1;j<=1;j+=2){
                    Vec3d ground=mid.add(0,.072,0).add(side.multiply(j*(.22+t*.105)));
                    cut(ground,dir,side,UP,half+.32,j*.49,.12*fade,fade);
                }
                spray(mid.add(0,.18,0),dir,UP,side,t,fade,m.seed,42,half);
                return;
            }
            int i=m.stage;
            boolean heavy=i==4 || end;
            double angle=TILT[i],sign=(i&1)==0?1:-1;
            Vec3d axis=dir.multiply(Math.cos(angle)).add(UP.multiply(Math.sin(angle)));
            Vec3d normal=UP.multiply(Math.cos(angle)).subtract(dir.multiply(Math.sin(angle)));
            Vec3d center=m.b.subtract(eye).add(0,scale*.13*(i%3-1),0);
            double reach=(end?4.95:heavy?3.25:2.08+.23*(i%3))*scale;
            double open=Math.min(1,t/1.35);
            double half=reach*(.68+.32*open+.014*t);
            double force=fade*fade;
            double width=(end?.7:heavy?.48:.32)*force;
            // Bias the ink plane to both faces so a large victim cannot hide the cut.
            double bend=sign*(end?.05:i%3==0?.63:.20);
            cut(center,axis,normal,side,half,bend,width,fade);
            for(int j=-1;j<=1;j+=2){
                Vec3d at=center.add(side.multiply(j*scale*.48)).add(normal.multiply(j*(.16+.024*t)));
                cut(at,axis,normal,side,half*.83,bend*.67,width*.26,fade*.88);
            }
            if(i==2 || i==4 || i==7 || i==8 || end){
                crescent(center,dir,side,scale,t,sign,force);
                if(heavy)crescent(center,dir,side,scale*1.28,t,-sign,force);
            }
            if(end){
                for(int j=-1;j<=1;j+=2){
                    double r=Math.max(0,t-(j+1)*.64);
                    if(r<=0)continue;
                    Vec3d diagonal=dir.add(0,j*.81,0).normalize();
                    cut(center,diagonal,UP.add(dir.multiply(-j*.81)).normalize(),side,
                            Math.min(1,.32+r*.43)*3.18*scale,j*.13,width*.54,fade);
                }
            }
            double flash=Math.max(0,1-t/(heavy?4:2.4));
            if(flash>0)for(int j=0;j<7;j++){
                double a=j*.449+i;
                Vec3d ray=axis.multiply(Math.cos(a)).add(normal.multiply(Math.sin(a)));
                line(center.add(side.multiply(.52)),ray,ray.crossProduct(side),(.58+j%3*.36)*flash,
                        .078*flash,flash,0xffedbc);
            }
            spray(center,axis,normal,side,t,fade,m.seed,end?90:heavy?54:28,0);
        }

        private void line(Vec3d p,Vec3d along,Vec3d across,double length,double width,double alpha,int color){
            Vec3d v=along.multiply(length),w=across.multiply(width);
            quad(p.subtract(v),p.add(w),p.add(v),p.subtract(w),alpha,color);
        }
        // Adjacent bands share vertices. No coplanar overpaint when translucent quads sort.
        static final double[] OFFSET={-1,-.52,.12,.39,.55,.66,1.24};
        static final int[] PIGMENT={0x200e0a,0x471608,0xc03d09,0xff921b,0xfff3cd,0xff6b09};
        private void cut(Vec3d p,Vec3d u,Vec3d v,Vec3d z,double half,double bend,double width,double alpha){
            if(width<.009)return;
            Vec3d prev=p.subtract(u.multiply(half)),edge=Vec3d.ZERO;
            for(int k=1;k<=14;k++){
                double x=k/7.-1,f=1-x*x;
                Vec3d next=p.add(u.multiply(x*half)).add(v.multiply(f*bend)).add(z.multiply(x*f*bend));
                Vec3d w=v.multiply(width*f*(1-.43*x));
                Vec3d a=prev.subtract(edge),b=next.subtract(w);
                for(int j=0;j<PIGMENT.length;j++){
                    Vec3d c=next.add(w.multiply(OFFSET[j+1])),d=prev.add(edge.multiply(OFFSET[j+1]));
                    quad(a,b,c,d,alpha*(j==5?.28:j==0?.72:1),PIGMENT[j]);
                    a=d;b=c;
                }
                prev=next;edge=w;
            }
        }
        private void crescent(Vec3d p,Vec3d dir,Vec3d side,double size,double t,double sign,double alpha){
            Vec3d last=null,lip=null,rim=null;
            for(int j=0;j<=28;j++){
                double f=j/28.,a=sign*(f*4.76+t*.29);
                Vec3d radial=dir.multiply(Math.cos(a)).add(side.multiply(Math.sin(a)));
                Vec3d q=p.add(radial.multiply(size*(1.14+.57*f+.064*t))).add(0,sign*(f-.5)*1.73,0);
                double taper=Math.sin(f*Math.PI)*alpha;
                Vec3d edge=q.add(0,.27*taper,0),light=edge.add(0,.063*taper,0);
                if(last!=null){
                    quad(last,q,edge,lip,alpha*.84,0x48180a);
                    quad(lip,edge,light,rim,alpha,0xffb54b);
                }
                last=q;lip=edge;rim=light;
            }
        }
        private void spray(Vec3d p,Vec3d axis,Vec3d normal,Vec3d side,double t,double fade,int seed,int count,double track){
            for(int j=0;j<count;j++){
                double a=j*2.399963+seed,b=Math.sin(a*3.71);
                double speed=(.15+.29*Math.abs(b))*(count>60?1.42:1);
                Vec3d v=axis.multiply(Math.cos(a)*speed).add(normal.multiply(Math.sin(a)*speed*.73))
                        .add(side.multiply(.19*b)).add(0,track>0?.32:.13,0);
                double age=t+.32;
                Vec3d pos=p.add(v.multiply(age/(1+.045*age))).add(0,-.012*age*age,0);
                if(track>0)pos=pos.add(axis.multiply(track*Math.sin(a*4)));
                Vec3d tangent=v.multiply(1/Math.pow(1+.045*age,2)).add(0,-.024*age,0);
                Vec3d across=tangent.crossProduct(side).normalize();
                boolean ink=j%4==0;
                line(pos,tangent,across,(ink?.88:1.39)*fade,(ink?.068:.026)*fade,fade,
                        ink?0x2a0f0a:j%3==0?0xffeca2:0xff7817);
            }
        }
    }
}
