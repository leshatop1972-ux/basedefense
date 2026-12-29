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

    private record Edge(float time,Vec3d heel,Vec3d tip,boolean blue) {}
    private static final HashMap<Integer,ArrayDeque<Edge>> ribbons=new HashMap<>();
    private static void bind(ClientWorld w){
        if(world!=w){marks.clear();ribbons.clear();world=w;}
    }

    // Match the model transform in LivingEntityRenderer. Sample in world coordinates
    // before the player turns, so the previous edge cannot rotate with the new pose.
    static void sample(PlayerEntity p,KatanaClient.State state,float sc,float age){
        boolean rift=com.lesha_top1972.basedefense.client.skill.SkillClient.rift(p.getId());
        if(p.isInvisible() || !((age>=16.6f && age<=21) || (!rift && age>=47 && age<=52))) return;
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
        path.addLast(new Edge(now,heel,tip,rift));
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
                    brush.quad(base.lerp(tip,.18),a.lerp(b,.18),b,tip,.61*f,edge.blue?0x0c1541:0x31130b);
                    brush.quad(base.lerp(tip,.72),a.lerp(b,.72),b,tip,.87*f,edge.blue?0x186fff:0xd34e0e);
                    brush.quad(base.lerp(tip,.953),a.lerp(b,.953),b,tip,f,edge.blue?0x99ffff:0xffd18a);
                }
                base=a;tip=b;
            }
        }
    }

    static void init(){
        ClientPlayNetworking.registerGlobalReceiver(com.lesha_top1972.basedefense.skill.MetalRing.FX,(client,handler,b,sender)->{
            int index=b.readByte();
            Vec3d at=point(b),axis=Vec3d.fromPolar(0,b.readFloat());
            client.execute(()->{
                if(client.getNetworkHandler()!=handler || client.world==null || index<0 || index>2)return;
                bind(client.world);
                if(marks.size()>=48)marks.removeFirst();
                marks.add(new Mark(11+index,axis,at,0,KatanaClient.now(),0));
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(Severance.FX,(client,handler,b,sender)->{
            int actor=b.readInt(), stage=b.readByte();
            float height=b.readFloat();
            Vec3d from=point(b),to=point(b);
            client.execute(()->{
                if(client.getNetworkHandler()!=handler || client.world==null || stage< -3 || stage>10)return;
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
            if(m.stage>=11){
                if(t>=18)it.remove();
                else if(eye.squaredDistanceTo(m.b)<=48*48)brush.clang(m.b.subtract(eye),m.a,m.stage-11,t);
                continue;
            }
            if(t>=Brush.life(m.stage)){it.remove();continue;}
            if(eye.squaredDistanceTo(m.b)<=48*48)brush.draw(m,eye,t);
        }
    }

    static void lock(MatrixStack matrices,VertexConsumerProvider buffers,Vector3f point,Vector3f axis,float age){
        var brush=new RenderBrush(matrices,buffers.getBuffer(RenderLayer.getEntityTranslucentEmissive(WHITE)));
        brush.lockLight(new Vec3d(point.x,point.y,point.z),new Vec3d(axis.x,axis.y,axis.z),age);
    }

    static void glint(MatrixStack matrices,VertexConsumerProvider buffers,Vector3f point,float age,boolean rift){
        if(!rift && !Brush.accent(age))return;
        var brush=new RenderBrush(matrices,buffers.getBuffer(RenderLayer.getEntityTranslucentEmissive(WHITE)));
        if(rift)brush.gather(new Vec3d(point.x,point.y,point.z),age);
        else brush.drawGuard(new Vec3d(point.x,point.y,point.z),age);
    }

    private record RenderBrush(MatrixStack matrices,VertexConsumer vertices) implements Brush, RingArt {
        void vertex(Vec3d p,int rgb,int alpha){
            var e=matrices.peek();
            vertices.vertex(e.getPositionMatrix(),(float)p.x,(float)p.y,(float)p.z)
                    .color(rgb>>16,(rgb>>8)&255,rgb&255,alpha).texture(.5f,.5f)
                    .overlay(OverlayTexture.DEFAULT_UV).light(0xf000f0).normal(e.getNormalMatrix(),0,1,0).next();
        }
        public void gradient(Vec3d a,Vec3d b,Vec3d c,Vec3d d,int ca,int cb,int cc,int cd){
            paint(a,ca);paint(b,cb);paint(c,cc);paint(d,cd);
        }
        private void paint(Vec3d p,int argb){
            vertex(p,argb&0xffffff,argb>>>24);
        }
        public void quad(Vec3d a,Vec3d b,Vec3d c,Vec3d d,double alpha,int rgb){
            int opacity=(int)(255*Math.min(1,alpha));
            if(opacity<4)return;
            vertex(a,rgb,opacity);vertex(b,rgb,opacity);vertex(c,rgb,opacity);vertex(d,rgb,opacity);
        }
    }

    /** Both the live renderer and offline studio consume these exact world-space quads. */
    interface Brush extends RiftArt {
        default CutDirection direction(){return CutDirection.LIVE;}
        Ink COPPER=new Ink(0x130c11,0x812607,0xff740d,0xfff5b9);
        Ink WHITE_HEAT=new Ink(0x10090d,0xa43309,0xffae32,0xfffefa);
        void quad(Vec3d a,Vec3d b,Vec3d c,Vec3d d,double alpha,int rgb);
        double[] TILT={.52,-.96,.13,1.22,-.36,-.73,.94,-.21,-1.15,.08};
        Vec3d UP=new Vec3d(0,1,0);

        static boolean accent(double age){return age>9 && age<16.75 || age>81 && age<84;}

        // Model space in blocks. Sparks converge on the actual guard at the draw.
        default void drawGuard(Vec3d guard,float age){
            boolean seat=age>81;
            double power=seat?KatanaMotion.pulse(age,81,82,84):KatanaMotion.pulse(age,9,15.5f,16.75f);
            Vec3d run=new Vec3d(.13,seat?.15:-.09,-1),up=new Vec3d(0,-1,0),side=new Vec3d(1,0,0);
            double span=seat?.55:.26+1.21*power;
            stroke(WHITE_HEAT,guard,run,up,side,span,.01,.088*power,power,1,11);
            line(guard,side,up,.67*power,.032*power,power,0xffd379);
            line(guard,up,run,.29*power,.029*power,power,0xfffbc6);
            for(int j=0;j<16;j++){
                double phase=seat?(age-81)/3:1-(age*.22+j*.381)%1;
                Vec3d axis=run.multiply(Math.cos(j*2.4)).add(up.multiply(.55*Math.sin(j*2.4)))
                        .add(side.multiply(.41*Math.sin(j*3.71)));
                line(guard.add(axis.multiply(.12+phase*span)),axis,up,.135*phase,.016*power,
                        power*Math.sin(phase*Math.PI),j%3==0?0xffefb2:0xff7c11);
            }
        }

        static double life(int stage){return stage==-3?29:stage==10?38:stage==9?22:stage<0?11:13;}
        default void draw(Mark m,Vec3d eye,double t){
            if(m.stage==-3){seam(m.a.subtract(eye),m.b.subtract(eye),t,direction());return;}
            if(m.stage==10){shatter(m.b.subtract(eye),m.a,t,m.height,m.seed,direction());return;}
            boolean dash=m.stage<0,end=m.stage==9;
            double life=life(m.stage);
            Vec3d dir=dash?m.b.subtract(m.a).normalize():m.a;
            Vec3d side=dir.crossProduct(UP).normalize();
            double scale=Math.max(.74,Math.min(1.55,m.height*.54));
            double fade=1-t/life;
            CutDirection art=direction();
            if(dash){
                double half=m.a.distanceTo(m.b)*.5;
                Vec3d mid=m.a.add(m.b).multiply(.5).subtract(eye);
                boolean back=m.stage==-2;
                // The initial jet climbs with the edge. The return fans down to the boots.
                Vec3d axis=dir.add(0,(back?-.55:.62)/(half+.8),0);
                Vec3d wake=mid.add(0,1.04,0);
                // Split the wake into a lifting front, torn tail and skimming dust.
                double surge=Math.min(1,.78+t*.35);
                stroke(COPPER,wake,axis,UP,side,half+1.26,back?.41:-.34,.63*fade*fade,fade,surge,13);
                for(int j=0;j<6;j++){
                    double n=(j-2.5)*.23;
                    Vec3d at=wake.add(side.multiply(n)).add(0,n*(1+t*.105),0)
                            .subtract(dir.multiply(half*(.24+.18*Math.sin(j*31))));
                    line(at,axis.add(0,-n*.17,0),UP,(half+.72)*(.48+.39*Math.abs(Math.sin(j*31))),
                            (.009+.018*(j%3))*fade,fade,j%3==0?0x1d0c0d:0xffba57);
                }
                for(int j=-1;j<=1;j+=2){
                    Vec3d ground=mid.add(0,.072,0).add(side.multiply(j*(.22+t*.105)));
                    stroke(COPPER,ground,dir,side,UP,half+.32,j*.49,.12*fade,fade,1,j);
                }
                if(art.fracture()>0){
                    threads(WHITE_HEAT,wake,axis.negate(),UP,side,half*1.17*art.fracture(),t/6,m.seed);
                    if(back)drift(COPPER,mid,dir,side,UP,half,t,10,m.seed);
                    pressure(COPPER,mid.add(0,.063,0),dir,side,UP,art.fracture(),t,9,m.seed);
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
            // Pull the penultimate cut into the point of impact before the last snap.
            if(i==8)fade*=1-art.fracture()*Math.min(1,Math.max(0,(t-2)/3.65));
            if(fade<=0)return;
            double force=fade*fade;
            double reveal=Math.min(1,.66+t*.31);
            double half=(end?4.52:heavy?3.24:i==8?1.46:2.18+.24*(i%3))*scale;
            double width=(end?.69:heavy?.51:i==8?.17:i%3==2?.19:.34)*force;
            // Anchor the midpoint in the victim. Sweep the ends around that hinge.
            double bow=sign*(end?.12:i%3==0?.81:i==4?.67:.22);
            Vec3d root=center.subtract(normal.multiply(bow));
            if((i==0 || i==5) && art.arc()>0){
                Vec3d plane=dir.negate().add(side.multiply(.26*sign)).normalize();
                // First arc rises high above the target. Tilt the return into
                // depth so that it opens along the outgoing low guard.
                Vec3d lift=i==0?UP:UP.multiply(.41).add(side.multiply(.88)).add(dir.multiply(.18));
                Vec3d pivot=center.add(0,(i==0?.12:-.09)*scale,0);
                sickle(COPPER,pivot,plane,lift,side,scale*(i==0?1.81:2.11),
                        art.arc()*(i==0?.78:.51),t,i==0?7.5:5.6,i==0?-1.17:-.86);
            }
            if(end && art.fracture()>0){
                drift(COPPER,center.add(0,-.71*scale,0),dir,side,UP,1.44*scale,t-1,14,m.seed);
                pressure(WHITE_HEAT,center.add(0,-.73*scale,0),dir,side,UP,scale*art.fracture()*1.37,t-.72,12,m.seed);
                threads(WHITE_HEAT,center,axis.negate(),normal,side,scale*5.2*art.fracture(),t/8,m.seed);
            }
            if(end){
                // A hairline under tension opens into a long fault. Two delayed
                // slivers peel off in depth, leaving a dark central silhouette.
                double snap=Math.min(1,t*1.65);
                width*=.09+.91*snap;
                reveal=1;
                // The exit side stays short of the planted hand.
                root=root.subtract(axis.multiply(half*.28));
                half*=.79;
                for(int j=-1;j<=1;j+=2){
                    double r=t-(j<0?.45:1.48);
                    if(r<=0)continue;
                    Vec3d diagonal=dir.add(0,j*(j<0?.58:1.13),0).normalize();
                    Vec3d across=diagonal.crossProduct(side).normalize();
                    stroke(COPPER,center.add(side.multiply(.27*j)),diagonal,across,side,
                            (j<0?3.63:2.39)*scale,j*.29,width*(j<0?.68:.36),fade,Math.min(1,.53+r*.51),i+j);
                }
                for(int j=0;j<23;j++){
                    double h=Math.sin(j*2.4),lift=Math.max(0,t-.75-.53*h);
                    if(lift<=0)continue;
                    double rise=lift/(1+.23*lift);
                    Vec3d v=dir.multiply(.39*h).add(side.multiply(.24*Math.cos(j*3.7)))
                            .add(0,.37+.67*Math.abs(Math.sin(j*1.76)),0);
                    Vec3d shard=center.add(0,-.8*scale-.016*lift*lift,0)
                            .add(dir.multiply(h*1.47)).add(v.multiply(rise));
                    line(shard,v,dir,(.23+.56*h*h)*force,.081*force,fade,j%3==0?0xffb63e:0x1d1011);
                }
            }
            stroke(end?WHITE_HEAT:COPPER,root,axis,normal,side,half,bow,width,fade,reveal,i);
            if(width>.026){
                // Wrap onto the visible faces as well as cutting through the core.
                for(int j=-1;j<=1;j+=2){
                    Vec3d lip=center.add(side.multiply(j*.43*scale));
                    stroke(WHITE_HEAT,lip.subtract(normal.multiply(.09*sign)),axis,normal,side,
                            scale*(end?1.53:1.02),.09*sign,width*.31,fade,reveal,17+i);
                }
            }
            // Hairlines on both faces break free of the main sweep at different speeds.
            for(int j=-1;j<=1;j+=2){
                Vec3d at=center.add(side.multiply(j*scale*.47)).add(normal.multiply(j*(.09+.033*t)));
                Vec3d tangent=axis.add(normal.multiply(.055*j*sign));
                line(at,tangent,normal,half*(j>0?.83:1.12),(.012+.072*width)*fade,fade,
                        j>0?0xffedb6:0xff8424);
            }
            if(i==2 || i==4 || i==7 || end && t>1)
                crescent(center,dir,side,scale*(end?1.42:1),t,sign,force);
            if(i==8 && t<6){
                // Draw the sparks inward in the last gap before the fracture.
                for(int j=0;j<25;j++){
                    double a=j*2.4+t*.14;
                    Vec3d ray=dir.multiply(Math.cos(a)).add(0,.54*Math.sin(a),0).add(side.multiply(.38*Math.sin(5*a)));
                    double radius=(1-t/6)*(.94+1.49*Math.abs(Math.sin(a*2)));
                    line(center.add(ray.multiply(radius)),ray,normal,.19*radius,.021,Math.sin(t*.52),0xffac32);
                }
            }
            double flash=Math.max(0,1-t/(heavy?3.4:1.92));
            if(flash>0){
                for(int j=-1;j<=1;j+=2){
                    Vec3d spark=center.add(side.multiply(.46*j));
                    line(spark,axis,normal,half*.76*flash,.047*flash,flash,0xffffdc);
                    for(int k=0;k<6;k++){
                        double tilt=.65*Math.sin(13*k+i);
                        Vec3d ray=axis.multiply(sign).add(normal.multiply(tilt));
                        double len=(.21+.067*k)*flash;
                        line(spark.add(ray.multiply(len)),ray,normal,len,.032*flash,flash,0xffe296);
                    }
                }
            }
            spray(center,axis,normal,side,t,fade,m.seed,end?90:heavy?54:28,0);
        }

        private void line(Vec3d p,Vec3d along,Vec3d across,double length,double width,double alpha,int color){
            Vec3d v=along.multiply(length),w=across.multiply(width);
            quad(p.subtract(v),p.add(w),p.add(v),p.subtract(w),alpha,color);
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
