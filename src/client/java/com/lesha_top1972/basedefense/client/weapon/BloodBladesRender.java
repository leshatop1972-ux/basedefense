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
        float life=Math.min(beat.next()-beat.hit(),stage==6?7.5f:5.5f);
        if(d< -3.5f || d>=life)return;
        float alpha=smooth((d+3.5f)/3)*(1-smooth((d-1.25f)/(life-1.25f)));
        float span=switch(stage){
            case 2 -> 1.6f;
            case 3 -> 2.1f;
            case 4 -> 3.3f;
            case 6 -> 2.85f;
            default -> 2.45f;
        };
        span+=Math.min(1.25f,Math.max(0,d));
        int segments=stage==4?28:stage==2?12:18;
        var out=buffers.getBuffer(RenderLayer.getEntityTranslucentEmissive(WHITE));
        var ink=new HammerRender.Ink(m.peek(),out);
        var lastMain=st.rig.main();
        var lastOff=st.rig.off();
        float renderAge=1-MinecraftClient.getInstance().getTickDelta();
        var current=st.history.sample(renderAge);
        float turn=BloodBladesMotion.turn(stage,t);
        // Stop laying ink when the cut is over. Let the mark hang in world space
        // instead of drawing the recovery sweep back through the player's head.
        float lag=Math.max(0,d-(stage==2?1.1f:2.15f));
        if(stage==2 || stage==4 || stage==6){
            var old=st.history.sample(renderAge+3.6f).inFrame(current,turn);
            dash(ink,old,BloodBladesMotion.lift(stage,t),alpha*(1-smooth(d/2.7f)));
        }
        for(int i=lag>0?0:1;i<=segments;i++){
            // World positions advance at tick speed even during the blade's contact hold.
            float u=i/(float)segments,ago=lag+u*span;
            float at=BloodBladesMotion.clock(stage,Math.max(0,now-ago));
            var root=st.history.sample(renderAge+ago);
            var next=st.sample(at,root.pitch());
            float yaw=BloodBladesMotion.turn(stage,at)-turn+root.yaw()-current.yaw();
            var origin=root.inFrame(current,turn);
            origin.y+=16*(BloodBladesMotion.lift(stage,t)-BloodBladesMotion.lift(stage,at));
            if(beat.right()){
                var main=relative(next.main(),origin,yaw);
                if(i>0)ribbon(ink,stage,lastMain,main,alpha,u,segments);
                lastMain=main;
            }
            if(beat.left()){
                var off=relative(next.off(),origin,yaw);
                if(i>0)ribbon(ink,stage,lastOff,off,stage==4?.78f*alpha:alpha,u,segments);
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
        int count=stage==6?7:4;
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
            velocity.normalize(2.39f+.58f*i).add(0,-.68f*(i%2),.19f*sign);
            var center=start.add(origin).fma(d,velocity).add(0,.29f*d*d,0);
            var flank=new Vector3f(at.normal()).rotateY(yaw).mul(.39f-.047f*i);
            var longAxis=velocity.add(0,.58f*d,0).mul(.87f);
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
    private static void dash(HammerRender.Ink ink,Vector3f old,float lift,float alpha){
        old.y=0;
        float distance=old.length();
        if(distance<6 || alpha<=0)return;
        // Only draw streaks along actual displacement, never through an obstacle on a blocked dash.
        var side=new Vector3f(old.z,0,-old.x).normalize();
        for(int j=0;j<6;j++){
            float sign=j%2==0?1:-1;
            var end=new Vector3f(side).mul(sign*(6.2f+j*.93f)).add(0,16*lift+5+j*3,0);
            var tail=new Vector3f(end).fma(.94f-.08f*(j%3),old);
            var width=new Vector3f(side).mul(.32f).add(0,.6f-.05f*j,0);
            ink.shard(tail,end,width,.74f,0x8a0019,0xff3a24,.83f*alpha);
            ink.shard(tail,end,width.mul(.31f),.8f,0xff5625,0xffebac,alpha);
        }
    }

    private static void ribbon(HammerRender.Ink ink,int stage,Blade a,Blade b,float alpha,float u,int segments){
        float v=u-1f/segments;
        float h=alpha*(1-v*v),k=alpha*(1-u*u);
        if(stage==2){
            // A point moving along its own axis needs a folded wake.
            var tip=a.tip();
            var back=b.tip();
            for(int i=0;i<2;i++){
                var flank=new Vector3f(i==0?a.edge():a.normal()).mul(1.52f*(1-v));
                var fold=new Vector3f(i==0?b.edge():b.normal()).mul(1.52f*(1-u));
                ink.band(new Vector3f(tip).sub(flank),tip,back,new Vector3f(back).sub(fold),
                        0x980014,0xffedaf,h,k);
                ink.band(tip,new Vector3f(tip).add(flank),new Vector3f(back).add(fold),back,
                        0xfff4ce,0xe91618,h,k);
            }
            return;
        }
        float width=switch(stage){case 3->.48f;case 4->.77f;case 6->.88f;default->.62f;};
        // The solid point stays at 1. The hot edge overshoots it near the middle
        // of the stroke and narrows to a hairline at the trailing end.
        float flare=stage==6?.37f:stage==4?.29f:.19f;
        float ra=1+flare*4*v*(1-v),rb=1+flare*4*u*(1-u);
        float wa=width*(1-v),wb=width*(1-u);
        var outer=a.point(ra,0,0);var outerB=b.point(rb,0,0);
        var lip=a.point(ra-.105f*wa,0,0);var lipB=b.point(rb-.105f*wb,0,0);
        var ridge=a.point(ra-.39f*wa,0,0);var ridgeB=b.point(rb-.39f*wb,0,0);
        var inner=a.point(ra-wa,0,0);var innerB=b.point(rb-wb,0,0);
        ink.band(a.point(ra+.065f*wa,0,0),outer,outerB,b.point(rb+.065f*wb,0,0),0x450014,0xff1716,h,k);
        ink.band(outer,lip,lipB,outerB,0xffac44,0xfff6c4,h,k);
        ink.band(lip,ridge,ridgeB,lipB,0xff7020,0xec081d,h*.97f,k*.97f);
        ink.band(ridge,inner,innerB,ridgeB,0xe90022,0x420014,h*.59f,k*.59f);
        if(u<.88f && (u<.35f || u>.46f)){
            ink.band(a.point(ra+.14f,0,0),a.point(ra+.14f-.066f*wa,0,0),
                    b.point(rb+.14f-.066f*wb,0,0),b.point(rb+.14f,0,0),0xf80715,0xffcc66,h,k);
        }
        if(u>.12f && u<.8f){
            var x=new Vector3f(ridge).lerp(inner,.48f);
            var y=new Vector3f(ridgeB).lerp(innerB,.48f);
            ink.band(x,new Vector3f(x).lerp(inner,.33f),new Vector3f(y).lerp(innerB,.33f),y,
                    0x360010,0xff2326,h*.91f,k*.91f);
        }
    }
}
