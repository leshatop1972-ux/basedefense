package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.client.weapon.fp.FpFx;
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
    private static final FpFx BRUSH=new FpFx(WHITE,.5f,.5f);
    private static final double[] TILT={.52,-.96,.13,1.22,-.36,-.73,.94,-.21,-1.15,.08};
    private static final Vec3d UP=new Vec3d(0,1,0);
    private static final ArrayDeque<Mark> marks=new ArrayDeque<>();
    private static ClientWorld world;
    private record Mark(int stage,Vec3d a,Vec3d b,float height,float birth,int seed) {}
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
        var brush=new Brush(ctx.matrixStack(),ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(WHITE)));
        blades(brush,eye,now);
        for(var it=marks.iterator();it.hasNext();){
            Mark m=it.next();
            double t=Math.max(0,now-m.birth);
            boolean dash=m.stage<0, end=m.stage==9;
            double life=end?14:dash?7:8;
            if(t>=life){it.remove();continue;}
            if(eye.squaredDistanceTo(m.b)>48*48)continue;
            Vec3d dir=dash?m.b.subtract(m.a).normalize():m.a;
            Vec3d side=dir.crossProduct(UP);
            double angle=dash?.085:TILT[m.stage];
            Vec3d axis=dir.multiply(Math.cos(angle)).add(UP.multiply(Math.sin(angle)));
            Vec3d normal=UP.multiply(Math.cos(angle)).subtract(dir.multiply(Math.sin(angle)));
            double scale=Math.max(.74,Math.min(1.55,m.height*.54));
            double half=dash?m.a.distanceTo(m.b)*.5+.65:(end?3.65:1.32+.14*(m.stage%3))*scale;
            Vec3d center=(dash?m.a.lerp(m.b,.5).add(0,1,0):m.b.add(0,scale*.11*(m.stage%3-1),0)).subtract(eye);
            double fade=Math.pow(1-t/life,1.6), flash=Math.max(0,1-t/(end?5:3));
            int sign=(m.stage&1)==0?1:-1;
            double bow=sign*(dash?.48:end?.07:.13);
            double w=(dash?.34:end?.44:.19)*fade;
            brush.arc(center,axis,normal,side,half,bow,w,.82*fade,0x200b07);
            brush.arc(center.add(normal.multiply(w*.56)),axis,normal,side,half*1.05,bow,w*.52,.89*fade,0xb83b09);
            brush.arc(center.add(normal.multiply(w*.94)),axis,normal,side,half*1.12,bow,w*.21,fade,0xff8e23);
            if(flash>0)brush.arc(center.add(normal.multiply(w)),axis,normal,side,half*1.19,bow,w*.084,Math.sqrt(flash),0xfff3c7);
            for(int j=0;j<(dash?5:2);j++){
                double shift=(j%2==0?1:-1)*(.12+j*.095+t*.021);
                brush.arc(center.add(normal.multiply(shift)).add(side.multiply(shift)),axis,normal,side,
                        half*(1.16-.1*j),bow*(j%2==0?1.3:-.74),(.009+j*.002)*fade,fade,0xffab42);
            }
            if(end) {
                for(int j:new int[]{-1,1})brush.arc(center,dir.add(0,j*1.35,0),UP.add(dir.multiply(-j*1.35)),side,
                        1.07+.02*t,0,w*.092,fade,0xff9225);
            }
            // Narrow splinters follow ballistic paths in the impact plane with depth scatter.
            for(int j=0;j<(end?36:dash?18:11);j++){
                double a=j*2.399963+m.seed;
                Vec3d v=axis.multiply(Math.cos(a)*(.16+.055*(j%6))).add(normal.multiply(.09+.21*Math.sin(a)))
                        .add(side.multiply(.16*Math.sin(a*3)));
                Vec3d pos=center.add(v.multiply(t+.48)).add(0,-.018*t*t,0);
                if(dash)pos=pos.add(axis.multiply(half*Math.sin(a)));
                Vec3d tip=v.add(0,-.036*t,0).multiply(.48*fade);
                Vec3d edge=normal.multiply(.013*fade);
                brush.quad(pos.subtract(tip),pos.add(edge),pos.add(tip),pos.subtract(edge),fade,j%3==0?0xffdd92:0xe96717);
            }
        }
    }

    private record Brush(MatrixStack matrices,VertexConsumer vertices){
        void quad(Vec3d a,Vec3d b,Vec3d c,Vec3d d,double alpha,int rgb){
            float[] color={((rgb>>16)&255)/255f,((rgb>>8)&255)/255f,(rgb&255)/255f,(float)alpha};
            BRUSH.quadA(vertices,matrices,a.toVector3f(),b.toVector3f(),c.toVector3f(),d.toVector3f(),color,color,color,color);
        }
        void arc(Vec3d center,Vec3d axis,Vec3d normal,Vec3d side,double half,double bow,double width,double alpha,int rgb){
            Vec3d left=center.subtract(axis.multiply(half)),right=left;
            for(int j=1;j<=18;j++){
                double f=j/9.-1,shape=1-f*f;
                Vec3d p=center.add(axis.multiply(f*half)).add(normal.multiply(shape*bow)).add(side.multiply(shape*f*bow));
                Vec3d e=normal.multiply(width*shape*(1-.38*f));
                Vec3d l=p.subtract(e),r=p.add(e);
                quad(left,l,r,right,alpha,rgb);
                left=l;right=r;
            }
        }
    }
}
