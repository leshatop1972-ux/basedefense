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

/** Matched rigid blades with a dark fuller and a bright cutting bevel.
 * All geometry grows from the solved palm. No item-model rotation or camera-space sprites. */
public final class BloodBladesRender {
    private BloodBladesRender(){}
    private static final Identifier WHITE=new Identifier(Basedefense.MOD_ID,"textures/fx/skill_white.png");
    private static final FpFx FX=new FpFx(WHITE,.5f,.5f);
    private static final float[] U={0,.09f,.17f,.24f,.33f,.41f,.56f,.69f,.81f,.92f,1};
    private static final float[] WIDTH={.50f,.50f,1.49f,1.36f,1.28f,1.24f,1.16f,1.05f,.88f,.47f,0};
    private static final int HOT=0xff9680,RED=0xc51227,CORE=0x500b1d,SHADE=0x190e19;
    public static boolean draw(LivingEntity entity,Arm arm,MatrixStack m,VertexConsumerProvider buffers,int light){
        if(!(entity instanceof AbstractClientPlayerEntity p) || !BloodBladesClient.poses(p))return false;
        if(arm!=p.getMainArm())return true;
        var st=BloodBladesClient.state(p);
        if(st==null || st.rig==null)return false;
        int overlay=LivingEntityRenderer.getOverlay(p,0);
        st.arms.draw(p,m,buffers,light,overlay);
        m.push();
        m.scale(.0625f,.0625f,.0625f);
        var mesh=new Surface(buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE)),m.peek(),light,overlay);
        mesh.build(st.rig.main(),-1);
        mesh.build(st.rig.off(),1);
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
        void build(Blade blade,int sign){
            for(int face=-1;face<=1;face+=2){
                var normal=new Vector3f(blade.normal()).mul(face);
                Vector3f spine=null,ridge=null,vein=null,bevel=null,lip=null;
                for(int i=0;i<U.length;i++){
                    float u=U[i],width=WIDTH[i],drift=sign*u*(1-u)*2.25f;
                    float h=face*width;
                    var a=blade.point(u,drift-sign*width,0);
                    var b=blade.point(u,drift-sign*.28f*width,h*.35f);
                    var c=blade.point(u,drift+sign*.09f*width,h*.31f);
                    var d=blade.point(u,drift+sign*.86f*width,h*.11f);
                    var e=blade.point(u,drift+sign*width,0);
                    if(i!=0){
                        facet(spine,ridge,b,a,SHADE,CORE,normal,false);
                        facet(ridge,vein,c,b,CORE,0x8e1227,normal,false);
                        facet(vein,bevel,d,c,0x450617,RED,normal,false);
                        facet(bevel,lip,e,d,RED,i>=7?0xffe0bd:HOT,normal,true);
                    }
                    spine=a;ridge=b;vein=c;bevel=d;lip=e;
                }
            }
            collar(blade,-3.8f,3,.74f,.71f,SHADE,CORE);
            for(int i=0;i<5;i++)collar(blade,-3+i,-2.72f+i,.81f,.78f,CORE,0xbc3340);
            collar(blade,-4,-3.25f,.91f,.78f,SHADE,RED);
            collar(blade,2.5f,3.25f,2.34f,.83f,SHADE,RED);
            collar(blade,3.25f,3.8f,1.39f,.77f,CORE,HOT);
        }
        void collar(Blade blade,float start,float end,float x,float y,int dark,int bright){
            float lo=start/blade.length(),hi=end/blade.length();
            for(int i=0;i<4;i++){
                int j=(i+1)%4;
                float a=i<2?x:-x,b=i==0||i==3?y:-y,c=j<2?x:-x,d=j==0||j==3?y:-y;
                var n=new Vector3f(blade.edge()).mul(a+c).fma(b+d,blade.normal()).normalize();
                facet(blade.point(lo,a,b),blade.point(hi,a,b),blade.point(hi,c,d),blade.point(lo,c,d),dark,bright,n,false);
            }
            for(float u:new float[]{lo,hi})facet(blade.point(u,x,y),blade.point(u,x,-y),
                    blade.point(u,-x,-y),blade.point(u,-x,y),dark,bright,blade.axis(),false);
        }
    }
    private static float[] ink(float alpha){return new float[]{.20f,.005f,.065f,alpha};}
    private static float[] scarlet(float alpha){return new float[]{1,.045f,.11f,alpha};}
    private static float[] hot(float alpha){return new float[]{1,.71f,.51f,alpha};}
    private static void trails(BloodBladesClient.State st,MatrixStack m,VertexConsumerProvider buffers){
        int stage=st.stage;
        var beat=beat(stage);
        float now=st.elapsed(),t=st.ageAtRender,d=now-beat.hit();
        if(d< -3.5f || d>5.4f)return;
        float alpha=pulse(d,-3.5f,0,5.4f);
        float span=switch(stage){
            case 2 -> 1.6f;
            case 3 -> 2.1f;
            case 4 -> 3.3f;
            case 6 -> 2.85f;
            default -> 2.45f;
        };
        span+=Math.min(1.25f,Math.max(0,d));
        int segments=stage==4?28:stage==2?12:18;
        var out=FX.translucent(buffers);
        var lastMain=st.rig.main();
        var lastOff=st.rig.off();
        float renderAge=1-MinecraftClient.getInstance().getTickDelta();
        var current=st.history.sample(renderAge);
        float turn=BloodBladesMotion.turn(stage,t);
        for(int i=1;i<=segments;i++){
            // World positions advance at tick speed even during the blade's contact hold.
            float u=i/(float)segments,ago=u*span;
            float at=BloodBladesMotion.clock(stage,Math.max(0,now-ago));
            var root=st.history.sample(renderAge+ago);
            var next=st.sample(at,root.pitch());
            float yaw=BloodBladesMotion.turn(stage,at)-turn+root.yaw()-current.yaw();
            var origin=root.inFrame(current,turn);
            origin.y+=16*(BloodBladesMotion.lift(stage,t)-BloodBladesMotion.lift(stage,at));
            if(beat.right()){
                var main=relative(next.main(),origin,yaw);
                ribbon(m,out,stage,lastMain,main,alpha,u,segments);
                lastMain=main;
            }
            if(beat.left()){
                var off=relative(next.off(),origin,yaw);
                ribbon(m,out,stage,lastOff,off,stage==4?.63f*alpha:alpha,u,segments);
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
            var at=st.sample(hit,root.pitch());
            var before=st.sample(hit-.28f,root.pitch());
            if(beat.right())shed(m,out,before.main(),at.main(),origin,angle,stage,d,-1);
            if(beat.left())shed(m,out,before.off(),at.off(),origin,angle,stage,d,1);
        }
    }
    private static void shed(MatrixStack m,VertexConsumer out,Blade before,Blade at,Vector3f origin,
                             float angle,int stage,float d,int sign){
        int count=stage==6?5:3;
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

        return new Blade(new Vector3f(b.hand()).rotateY(yaw*DEG).add(shift),
                new Vector3f(b.axis()).rotateY(yaw*DEG),new Vector3f(b.edge()).rotateY(yaw*DEG),
                new Vector3f(b.normal()).rotateY(yaw*DEG),b.length());
    }
    private static void ribbon(MatrixStack m,VertexConsumer out,int stage,Blade a,Blade b,
                               float alpha,float u,int segments){
        float prev=u-1f/segments;
        float h=alpha*(1-prev*prev),k=alpha*(1-u*u);
        float width=switch(stage){
            case 2 -> .17f;
            case 3 -> .36f;
            case 4 -> .64f;
            case 5 -> .47f;
            case 6 -> .72f;
            default -> .52f;
        };
        if(stage==2){
            // A thrust sweeps almost no area. Give its tip a narrow folded wake
            // in two planes so it remains visible along the shoulder camera axis.
            var tip=a.tip();
            var back=b.tip();
            var flank=new Vector3f(a.edge()).mul(.63f*(1-prev));
            var fold=new Vector3f(a.normal()).mul(.42f*(1-prev));
            FX.quadA(out,m,new Vector3f(tip).sub(flank),new Vector3f(tip).add(flank),
                    new Vector3f(back).add(flank),new Vector3f(back).sub(flank),
                    scarlet(h),hot(h),hot(k),scarlet(k));
            FX.quadA(out,m,new Vector3f(tip).sub(fold),new Vector3f(tip).add(fold),
                    new Vector3f(back).add(fold),new Vector3f(back).sub(fold),
                    ink(h),hot(h),hot(k),ink(k));
        }
        if(u<.85f && (u<.4f || u>.48f)){
            float gap=stage==4?.12f:.075f;
            FX.quadA(out,m,a.point(1+gap,0,0),a.point(1+gap-.035f*(1-prev),0,0),
                    b.point(1+gap-.035f*(1-u),0,0),b.point(1+gap,0,0),
                    scarlet(h),hot(h),hot(k),scarlet(k));
        }
        var a0=a.tip();
        var a1=a.point(1-.075f*(1-prev),0,0);
        var a2=a.point(1-width*(1-prev),0,0);
        var b0=b.tip();
        var b1=b.point(1-.075f*(1-u),0,0);
        var b2=b.point(1-width*(1-u),0,0);
        FX.quadA(out,m,a0,a1,b1,b0,hot(h),scarlet(h),scarlet(k),hot(k));
        FX.quadA(out,m,a1,a2,b2,b1,scarlet(h*.85f),ink(0),ink(0),scarlet(k*.85f));
        if(u>.15f && u<.85f && (stage==6 || u<.62f)){
            var x=new Vector3f(a0).lerp(a2,.72f);
            var y=new Vector3f(b0).lerp(b2,.72f);
            FX.quadA(out,m,x,new Vector3f(x).lerp(a2,.29f),new Vector3f(y).lerp(b2,.29f),y,
                    ink(h*.76f),scarlet(h*.3f),scarlet(k*.3f),ink(k*.76f));
        }
    }
}
