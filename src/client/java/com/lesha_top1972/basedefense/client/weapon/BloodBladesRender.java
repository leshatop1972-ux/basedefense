package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.client.weapon.BloodBladesMotion.Blade;
import com.lesha_top1972.basedefense.client.weapon.fp.FpFx;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import org.joml.Vector3f;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;
import static com.lesha_top1972.basedefense.weapon.BloodBladesSequence.beat;

/** A thick, dark coagulated spine, two asymmetric liquid facets and an incandescent bevel.
 * All geometry grows from the solved palm. No item-model rotation or camera-space sprites. */
public final class BloodBladesRender {
    private BloodBladesRender(){}
    private static final Identifier WHITE=new Identifier(Basedefense.MOD_ID,"textures/fx/skill_white.png");
    private static final FpFx FX=new FpFx(WHITE,.5f,.5f);
    private static final float[] U={0,.09f,.17f,.24f,.33f,.41f,.56f,.69f,.81f,.92f,1};
    private static final float[] WIDTH={.44f,.7f,1.53f,1.07f,1.87f,1.49f,1.72f,1.43f,1.07f,.64f,0};
    private static final int HOT=0xff7963,RED=0xf01a28,CORE=0x61081e,SHADE=0x27091a;
    public static boolean draw(LivingEntity entity,Arm arm,MatrixStack m,VertexConsumerProvider buffers,int light){
        if(!(entity instanceof AbstractClientPlayerEntity p) || !BloodBladesClient.poses(p))return false;
        if(arm!=p.getMainArm())return true;
        var st=BloodBladesClient.state(p);
        if(st==null || st.rig==null)return false;
        int overlay=LivingEntityRenderer.getOverlay(p,0);
        st.arms.draw(p,m,buffers,light,overlay);
        m.push();
        m.scale(.0625f,.0625f,.0625f);
        float time=p.age+MinecraftClient.getInstance().getTickDelta();
        float formation=.12f+.88f*st.formation();
        var mesh=new Surface(buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE)),m.peek(),light,overlay);
        mesh.build(st.rig.main(),-1,time*.31f,formation);
        mesh.build(st.rig.off(),1,time*.31f+2.2f,formation);
        if(st.stage>=0)trails(st,m,buffers);
        m.pop();
        return true;
    }

    private record Surface(VertexConsumer sink,MatrixStack.Entry transform,int light,int overlay){
        void vertex(Vector3f p,int rgb,Vector3f n,boolean lit){
            sink.vertex(transform.getPositionMatrix(),p.x,p.y,p.z)
                    .color(rgb>>16,rgb>>8&255,rgb&255,255).texture(.5f,.5f)
                    .overlay(overlay).light(lit?0xf000f0:light)
                    .normal(transform.getNormalMatrix(),n.x,n.y,n.z).next();
        }
        void facet(Vector3f a,Vector3f b,Vector3f c,Vector3f d,int root,int edge,Vector3f n,boolean lit){
            vertex(a,root,n,lit);vertex(b,edge,n,lit);vertex(c,edge,n,lit);vertex(d,root,n,lit);
        }
        void build(Blade blade,int sign,float phase,float formation){
            float len=blade.length()*formation;
            float scale=Math.min(1,len/12);
            for(int face=-1;face<=1;face+=2){
                var normal=new Vector3f(blade.normal()).mul(face);
                Vector3f spine=null,ridge=null,vein=null,bevel=null,lip=null;
                for(int i=0;i<U.length;i++){
                    float u=U[i],s=(float)Math.sin(phase-6*u);
                    float drift=sign*scale*u*(1-u)*(3.2f+s*.85f);
                    float width=scale*WIDTH[i]*(1+s*.06f);
                    float h=face*width;
                    var a=blade.point(u*formation,drift-sign*width,0);
                    var b=blade.point(u*formation,drift-sign*.28f*width,h*.43f);
                    var c=blade.point(u*formation,drift+sign*.09f*width,h*.39f);
                    var d=blade.point(u*formation,drift+sign*.81f*width,h*.11f);
                    var e=blade.point(u*formation,drift+sign*width,0);
                    if(i!=0){
                        facet(spine,ridge,b,a,SHADE,CORE,normal,false);
                        facet(ridge,vein,c,b,CORE,i%3==1?0xa10a31:0xc61132,normal,true);
                        facet(vein,bevel,d,c,0x80051e,RED,normal,true);
                        facet(bevel,lip,e,d,RED,i>=7?0xffb194:HOT,normal,true);
                    }
                    spine=a;ridge=b;vein=c;bevel=d;lip=e;
                }
            }
            // Two recessed barbs and a tapered, broken guard. Their tips lag behind the main edge.
            if(len>6){
                spur(blade,sign,formation,.27f,.43f,3.1f*scale,phase);
                spur(blade,sign,formation,.51f,.71f,2.55f*scale,phase+1);
                spur(blade,sign,formation,.14f,-.065f,2.8f*scale,phase+2);
                spur(blade,-sign,formation,.12f,.015f,2.25f*scale,phase+3);
            }
            // Twisted filaments around the fist join the blade to the skin.
            for(int strand=0;strand<2;strand++){
                Vector3f a=null,b=null;
                for(int i=0;i<=10;i++){
                    float u=i*.1f,angle=u*4.9f+phase*.39f+strand*3.14159f;
                    float radius=(2.17f-1.71f*u)*scale;
                    float x=(float)Math.cos(angle)*radius,y=(float)Math.sin(angle)*radius;
                    float at=(-2.1f+u*5.7f)*scale/blade.length();
                    var c=blade.point(at,x,y);
                    var d=blade.point(at+.73f*scale/blade.length(),x,y);
                    if(i>0)facet(a,b,d,c,CORE,RED,blade.normal(),true);
                    a=c;b=d;
                }
            }
        }
        void spur(Blade blade,int sign,float formation,float start,float end,float distance,float phase){
            var a=blade.point(start*formation,0,.06f);
            var b=blade.point(start*formation,-sign*distance*.77f,.25f);
            var c=blade.point(end*formation,-sign*(distance+.32f*(float)Math.sin(phase)),0);
            var d=blade.point((start*.58f+end*.42f)*formation,-sign*distance*.34f,-.15f);
            facet(a,b,c,d,CORE,RED,blade.normal(),true);
        }
    }
    private static float[] ink(float alpha){return new float[]{.20f,.005f,.065f,alpha};}
    private static float[] scarlet(float alpha){return new float[]{1,.045f,.11f,alpha};}
    private static float[] hot(float alpha){return new float[]{1,.47f,.33f,alpha};}
    private static void trails(BloodBladesClient.State st,MatrixStack m,VertexConsumerProvider buffers){
        int stage=st.stage;
        float t=st.ageAtRender,d=t-beat(stage).hit();
        if(d< -2.5f || d>4.6f)return;
        float alpha=pulse(d,-2.5f,0,4.6f);
        float span=(stage==2?1.85f:2.05f)+Math.min(1.42f,Math.max(0,d));
        int segments=stage==2?18:13;
        var out=FX.translucent(buffers);
        var lastMain=st.rig.main();
        var lastOff=st.rig.off();
        float renderAge=1-MinecraftClient.getInstance().getTickDelta();
        var current=st.history.sample(renderAge);
        float turn=BloodBladesMotion.turn(stage,t);
        for(int i=1;i<=segments;i++){
            float u=i/(float)segments,at=Math.max(0,t-u*span);
            var next=st.sample(at);
            var root=st.history.sample(renderAge+t-at);
            float yaw=BloodBladesMotion.turn(stage,at)-turn+root.yaw()-current.yaw();
            var origin=root.inFrame(current,turn);
            origin.y+=16*(BloodBladesMotion.lift(stage,t)-BloodBladesMotion.lift(stage,at));
            if(stage!=1){
                var main=relative(next.main(),origin,yaw);
                ribbon(m,out,stage,lastMain,main,alpha,u,segments);
                lastMain=main;
            }
            if(stage!=0){
                var off=relative(next.off(),origin,yaw);
                ribbon(m,out,stage,lastOff,off,stage==2?.57f*alpha:alpha,u,segments);
                lastOff=off;
            }
        }
        if(d>0){
            // A few disconnected drops retain the velocity of the actual cutting edge.
            float hit=beat(stage).hit();
            var root=st.history.sample(renderAge+d);
            var origin=root.inFrame(current,turn);
            origin.y+=16*BloodBladesMotion.lift(stage,t);
            float angle=root.yaw()-current.yaw()-turn;
            var at=st.sample(hit);
            var before=st.sample(hit-.28f);
            if(stage!=1)shed(m,out,before.main(),at.main(),origin,angle,stage,d,-1);
            if(stage==1 || stage==3)shed(m,out,before.off(),at.off(),origin,angle,stage,d,1);
        }
    }
    private static void shed(MatrixStack m,VertexConsumer out,Blade before,Blade at,Vector3f origin,
                             float angle,int stage,float d,int sign){
        int count=stage==3?4:3;
        float hit=beat(stage).hit();
        float yaw=(angle+BloodBladesMotion.turn(stage,hit))*DEG;
        float oldYaw=(angle+BloodBladesMotion.turn(stage,hit-.28f))*DEG;
        for(int i=0;i<count;i++){
            float u=.93f-.092f*i;
            float life=3.2f+.42f*i;
            if(d>=life)continue;
            Vector3f start=at.point(u,0,0).rotateY(yaw);
            var velocity=new Vector3f(start).sub(before.point(u,0,0).rotateY(oldYaw));
            if(velocity.lengthSquared()<.001f)continue;
            velocity.normalize(1.82f+.46f*i).add(0,-.68f*(i%2),.19f*sign);
            var center=start.add(origin).fma(d,velocity).add(0,.29f*d*d,0);
            var flank=new Vector3f(at.normal()).rotateY(yaw).mul(.39f-.047f*i);
            var longAxis=velocity.add(0,.58f*d,0).mul(.54f);
            float k=smooth(d/.62f)*(1-smooth(d/life));
            var tip=new Vector3f(center).add(longAxis);
            var tail=new Vector3f(center).sub(longAxis);
            FX.quadA(out,m,tail,new Vector3f(center).add(flank),tip,new Vector3f(center).sub(flank),
                    ink(0),scarlet(k),hot(.77f*k),ink(k));
        }
    }
    private static Blade relative(Blade b,Vector3f shift,float yaw){
        // The ribbon uses only the centreline, so the bevel basis stays in local space.
        return new Blade(new Vector3f(b.hand()).rotateY(yaw*DEG).add(shift),
                new Vector3f(b.axis()).rotateY(yaw*DEG),b.edge(),b.normal(),b.length());
    }
    private static void ribbon(MatrixStack m,VertexConsumer out,int stage,Blade a,Blade b,
                               float alpha,float u,int segments){
        float prev=u-1f/segments;
        float h=alpha*(1-prev*prev),k=alpha*(1-u*u);
        float width=stage==3?.48f:.36f;
        var a0=a.tip();
        var a1=a.point(1-.075f*(1-prev),0,0);
        var a2=a.point(1-width*(1-prev),0,0);
        var b0=b.tip();
        var b1=b.point(1-.075f*(1-u),0,0);
        var b2=b.point(1-width*(1-u),0,0);
        FX.quadA(out,m,a0,a1,b1,b0,hot(h),scarlet(h),scarlet(k),hot(k));
        FX.quadA(out,m,a1,a2,b2,b1,scarlet(h*.85f),ink(0),ink(0),scarlet(k*.85f));
        if(u>.15f && u<.85f && (stage==3 || u<.62f)){
            var x=new Vector3f(a0).lerp(a2,.72f);
            var y=new Vector3f(b0).lerp(b2,.72f);
            FX.quadA(out,m,x,new Vector3f(x).lerp(a2,.29f),new Vector3f(y).lerp(b2,.29f),y,
                    ink(h*.76f),scarlet(h*.3f),scarlet(k*.3f),ink(k*.76f));
        }
    }
}
