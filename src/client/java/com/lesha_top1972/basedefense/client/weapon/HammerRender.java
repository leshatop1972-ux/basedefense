package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.Basedefense;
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
import static com.lesha_top1972.basedefense.client.weapon.HammerMotion.*;
import static com.lesha_top1972.basedefense.weapon.HammerSequence.beat;

/** The wake follows the driving face, not the sword arc or a billboard on the camera. */
public final class HammerRender {
    private HammerRender(){}
    static final Identifier WHITE=new Identifier(Basedefense.MOD_ID,"textures/fx/skill_white.png");
    public static boolean draw(LivingEntity entity,Arm arm,MatrixStack m,VertexConsumerProvider buffers,int light){
        if(!(entity instanceof AbstractClientPlayerEntity p) || !HammerClient.poses(p))return false;
        if(arm!=p.getMainArm())return true;
        var st=HammerClient.state(p);
        if(st==null || st.frame==null)return false;
        int overlay=LivingEntityRenderer.getOverlay(p,0);
        st.arms.draw(p,m,buffers,light,overlay);
        m.push();
        m.scale(.0625f,.0625f,.0625f);
        double range=p.squaredDistanceTo(MinecraftClient.getInstance().gameRenderer.getCamera().getPos());
        boolean distant=range>24*24;
        var b=st.frame.body();
        boolean ring=st.input.stage()==RingMotion.TRACK;
        float d=ring?RingMotion.offset(st.ageAtRender):st.stage<0?-100:st.ageAtRender-beat(st.stage).hit;
        float glint=pulse(d,ring?-9:st.stage==3?-8:-3,-.2f,3.4f);
        m.push();
        m.translate(b.butt().x,b.butt().y,b.butt().z);
        m.multiply(b.rotation());
        var iron=buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE));
        HammerMesh.draw(m.peek(),iron,light,overlay,(ring?RingMotion.beatIndex(st.ageAtRender):st.stage)==1?-glint:glint,distant);
        m.pop();
        float delta=MinecraftClient.getInstance().getTickDelta();
        if(!distant){
            binding(m,iron,light,overlay,st,p.age+delta);
        }
        if(ring && !distant && d>-11 && d<3){
            var brush=new SeveranceFx.RenderBrush(m,buffers.getBuffer(RenderLayer.getEntityTranslucentEmissive(WHITE)));
            brush.charge(b,st.ageAtRender);
        }
        if(d>=-3.7f && d<5.3f && range<48*48)wake(m,buffers,st,d,delta,distant);
        m.pop();
        return true;
    }

    // The short binding follows the pommel with a separate delay for each link.
    // It has no state tied to frame rate, and cannot stretch after a teleport.
    private static void binding(MatrixStack m,VertexConsumer sink,int light,int overlay,HammerClient.State st,float time){
        var frame=st.frame;
        var b=frame.body();
        var anchor=b.point(0,.9f,1.44f);
        var start=anchor;
        var lag=new Vector3f();
        if(st.input.stage()!=-1){
            var old=st.input.frame(Math.max(0,st.ageAtRender-1.45f));
            lag.set(old.inPlayer(old.body().point(0,.9f,1.44f))).sub(frame.inPlayer(anchor))
                    .rotateY(-frame.pivot()*DEG);
            lag.mul(1/(3+lag.length()*.32f));
        }
        for(int i=0;i<5;i++){
            float f=(i+1)/5f;
            var dir=new Vector3f(lag).mul(f).add(.13f*(float)Math.sin(time*.22-i*.32),1,
                    .09f*(float)Math.cos(time*.29-i*.47));
            dir.fma(.79f*(1-f),b.side()).fma(-.35f,b.shaft());
            if(dir.lengthSquared()<.02f)dir.set(0,1,0);
            var end=new Vector3f(start).add(dir.normalize(i==4?1.23f:.99f));
            var cross=new Vector3f(dir).cross(b.face());
            if(cross.lengthSquared()<.01f)cross.set(dir).cross(b.side());
            float size=i==4?.39f:i==3?.27f:.224f;
            cross.normalize(size);
            var normal=new Vector3f(dir).cross(cross).normalize();
            for(int j=0;j<2;j++){
                int col=i==4?(j==0?0xf2b35b:0xac6638):i==3?0x3d2225:j==0?0xb43f2a:0x832623;
                var bar=new HammerMesh.Face(new Vector3f(start).sub(cross),new Vector3f(end).sub(cross),
                        new Vector3f(end).add(cross),new Vector3f(start).add(cross),normal,col,false);
                bar.draw(m.peek(),sink,light,overlay,null);
                cross.set(normal).mul(size*.6f);
                normal.set(dir).cross(cross).normalize();
            }
            start=end;
        }
    }

    /** One reusable vertex writer, with alpha in linear 0..1. */
    record Ink(MatrixStack.Entry matrix,VertexConsumer out){
        void v(Vector3f p,int rgb,float alpha){
            out.vertex(matrix.getPositionMatrix(),p.x,p.y,p.z).color(rgb>>16,rgb>>8&255,rgb&255,(int)(255*clamp(alpha)))
                    .texture(.5f,.5f).overlay(OverlayTexture.DEFAULT_UV).light(0xf000f0)
                    .normal(matrix.getNormalMatrix(),0,1,0).next();
        }
        void band(Vector3f a,Vector3f b,Vector3f c,Vector3f d,int outer,int inner,float start,float end){
            v(a,outer,start);v(b,inner,start);v(c,inner,end);v(d,outer,end);
        }
        void shard(Vector3f foot,Vector3f tip,Vector3f width,float waist,int base,int hot,float fade){
            var middle=new Vector3f(foot).lerp(tip,waist);
            v(foot,base,.09f*fade);v(new Vector3f(middle).add(width),base,fade);
            v(tip,hot,fade);v(middle.sub(width),hot,.81f*fade);
        }
    }
    private record Rim(Vector3f center,Vector3f span,Vector3f cheek){
        Vector3f at(float x,float y){return new Vector3f(center).fma(x,span).fma(y,cheek);}
        static Rim of(Body b,boolean peen,float angle,Vector3f shift){
            return new Rim(b.strike(peen).rotateY(angle).add(shift),
                    new Vector3f(b.shaft()).rotateY(angle).mul(peen?2.46f:4.04f),
                    new Vector3f(b.side()).rotateY(angle).mul(peen?1.3f:3.6f));
        }
    }

    private static void wake(MatrixStack m,VertexConsumerProvider buffers,HammerClient.State st,float d,float delta,boolean distant){
        boolean ring=st.input.stage()==RingMotion.TRACK;
        int stage=ring?RingMotion.beatIndex(st.ageAtRender):st.stage;
        boolean peen=beat(stage).backswing();
        float intensity=pulse(d,stage==2?-3.7f:stage==3?-2.55f:-2.35f,-.23f,stage==3?5.3f:3.8f);
        if(intensity<.02f)return;
        var ink=new Ink(m.peek(),buffers.getBuffer(ring?RenderLayer.getEntityTranslucentEmissive(WHITE):RenderLayer.getEntityTranslucent(WHITE)));
        float span=(ring?3.22f:stage==2?2.6f:stage==3?3.12f:2.03f)+Math.min(1.95f,Math.max(0,d));
        int segments=distant?8:stage==2?23:16;
        float ago=1-delta;
        // Discard previous positions after a teleport or a new tracking session.
        // Pitch must be sampled too: rotating the entire old arc with the new aim
        // would pull the tail off the ground when looking up after an impact.
        span=Math.min(span,st.history.available(ago));
        if(span<.08f)return;
        var current=st.history.sample(ago);
        var frame=st.frame;
        var last=Rim.of(frame.body(),peen,0,new Vector3f());
        for(int i=1;i<=segments;i++){
            float u=i/(float)segments;
            float delay=span*u;
            var root=st.history.sample(ago+delay);
            float aim=Math.max(-33,Math.min(36,st.input.aim()+root.pitch()-current.pitch()));
            var past=st.input.frame(Math.max(0,st.ageAtRender-delay),aim);
            float angle=past.pivot()-frame.pivot()+root.yaw()-current.yaw();
            var shift=root.inFrame(current,frame.pivot());
            shift.y+=16*(frame.lift()-past.lift());
            var next=Rim.of(past.body(),peen,angle*DEG,shift);
            float speed=last.center.distance(next.center)*segments/span;
            float opacity=intensity*smooth((speed-1.6f)/(ring?6f:11f));
            if(opacity>.025f){
                float h=opacity*(1-smooth(u-1f/segments)),k=opacity*(1-smooth(u));
                if(ring){
                    float spread=(1-u)*(stage==2?1.54f:.94f);
                    // The returning peen is edge-on at the bottom of the scoop.
                    // A second ribbon across the cheek keeps its path legible.
                    ink.band(last.at(0,1.2f),last.at(0,-1.2f),next.at(0,-1.2f),next.at(0,1.2f),
                            0xadebff,0x5c30d4,h*.62f,k*.62f);
                    ink.band(last.at(1,0),last.at(-1,0),next.at(-1,0),next.at(1,0),
                            0x995dff,0x201344,h*.84f,k*.84f);
                    ink.band(last.at(1.09f,0),last.at(.88f,0),next.at(.88f,0),next.at(1.09f,0),
                            0xfbf4ff,0x719fff,h,k);
                    ink.band(last.at(1+spread,0),last.at(1,0),next.at(1,0),next.at(1+spread,0),
                            0x423eb2,0xb767ff,h*.58f,k*.58f);
                    ink.band(last.at(-.77f,0),last.at(-.92f,0),next.at(-.92f,0),next.at(-.77f,0),
                            0x9adfff,0x5943bc,h,k);
                    last=next;
                    continue;
                }
                // Plate pressure, dark leading edge, two broken burnished borders.
                ink.band(last.at(1,0),last.at(-1,0),next.at(-1,0),next.at(1,0),
                        0xff932c,0x481732,h*.62f,k*.62f);
                ink.band(last.at(1.21f,0),last.at(.92f,0),next.at(.92f,0),next.at(1.21f,0),
                        0x321722,0xf39c41,h*.7f,k*.7f);
                ink.band(last.at(1.04f,0),last.at(.95f,0),next.at(.95f,0),next.at(1.04f,0),
                        0xffdb89,0xfff0bc,h,k);
                // Torn outer fan. The trailing edge tapers into the head path.
                float flare=(stage==3?.98f:.63f)*(1-u);
                if(i%7!=0){
                    ink.band(last.at(1.23f+flare,0),last.at(1.13f,0),next.at(1.13f,0),next.at(1.23f+flare,0),
                            0x713029,0xffb23d,h*.56f,k*.56f);
                    ink.band(last.at(1.28f+flare,0),last.at(1.2f+flare,0),
                            next.at(1.2f+flare,0),next.at(1.28f+flare,0),0xffe3aa,0xff6524,h,k);
                }
                if(i!=5 && i!=12){
                    float y=stage==1?-1:1;
                    ink.band(last.at(.18f,y),last.at(.18f,y*.85f),next.at(.18f,y*.85f),next.at(.18f,y),
                            0xffb453,0xaa4d21,h*.69f,k*.69f);
                }
                if(stage==3 || stage==2){
                    ink.band(last.at(-.9f,0),last.at(-1.03f,0),next.at(-1.03f,0),next.at(-.9f,0),
                            0xffd17b,0xbd571c,h*.78f,k*.78f);
                }
            }
            last=next;
        }
    }
}
