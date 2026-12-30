package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.client.weapon.fp.FpFx;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import org.joml.Vector3f;
import static com.lesha_top1972.basedefense.weapon.SpearSequence.*;

public final class SpearRender {
    private SpearRender(){}
    private static final Identifier WHITE=new Identifier(Basedefense.MOD_ID,"textures/fx/skill_white.png");
    private static final FpFx AIR=new FpFx(WHITE,.5f,.5f);
    private static final int[] WOOD={0x593623,0x69412b,0x533021,0x795039,0x543524,0x674332,0x523324,0x735039};
    private static final float[] X=new float[9],Z=new float[9];
    static {
        for(int j=0;j<=8;j++){X[j]=(float)Math.cos(j*Math.PI/4);Z[j]=(float)Math.sin(j*Math.PI/4);}
    }
    public static boolean draw(LivingEntity entity,Arm arm,MatrixStack m,VertexConsumerProvider buffers,int light){
        if(!(entity instanceof AbstractClientPlayerEntity p) || !SpearClient.poses(p))return false;
        if(arm!=p.getMainArm())return true;
        var st=SpearClient.state(p);
        if(st==null || st.rig==null)return false;
        int overlay=LivingEntityRenderer.getOverlay(p,0);
        st.arms.draw(p,m,buffers,light,overlay);
        m.push();
        m.scale(.0625f,.0625f,.0625f);
        m.push();
        var base=st.rig.butt();
        m.translate(base.x,base.y,base.z);
        m.multiply(st.rig.rotation());
        var mesh=new Mesh(buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE)),m.peek().getPositionMatrix(),m.peek().getNormalMatrix(),light,overlay);
        mesh.build();
        m.pop();
        float storm=com.lesha_top1972.basedefense.client.skill.SkillClient.stormAge(p.getId());
        if(storm>=0 && !p.isInvisible())StormFx.storm(p,st.rig,storm);
        else if(st.stage>=0)wind(m,buffers,st);
        m.pop();
        return true;
    }

    // Faceted ash shaft, overlapping leather windings, steel ferrules and a diamond-section point.
    record Mesh(VertexConsumer v,org.joml.Matrix4f position,org.joml.Matrix3f normal,int light,int overlay) {
        void vertex(float x,float y,float z,int rgb,float nx,float ny,float nz){
            v.vertex(position,x,y,z).color(rgb>>16,rgb>>8&255,rgb&255,255)
             .texture(.5f,.5f).overlay(overlay).light(light).normal(normal,nx,ny,nz).next();
        }
        void band(float y,float top,float r,float end,int color,float skew){
            for(int i=0;i<8;i++){
                int c=color==0?WOOD[i]:color;
                float nx=(X[i]+X[i+1])*.5411961f,nz=(Z[i]+Z[i+1])*.5411961f;
                for(int k=0;k<4;k++){
                    int j=i+(k==1||k==2?1:0);
                    float radius=k<2?r:end;
                    vertex(X[j]*radius,(k<2?y:top)+skew*X[j],Z[j]*radius,c,nx,0,nz);
                }
            }
        }
        void blade(float y,float top,float a,float b,float r,float s){
            for(int face:new int[]{-1,1})for(int sign:new int[]{-1,1}){
                int steel=sign*face>0?0xb8c9d5:0x657b90;
                float nx=sign*.34f,nz=face*.94f;
                vertex(0,y,face*r,steel,nx,0,nz);
                vertex(sign*a*.79f,y,face*r*.16f,steel,nx,0,nz);
                vertex(sign*b*.79f,top,face*s*.16f,steel,nx,0,nz);
                vertex(0,top,face*s,steel,nx,0,nz);
                int edge=0xf2f9ff;
                vertex(sign*a*.79f,y,face*r*.16f,edge,nx,0,nz);
                vertex(sign*a,y,0,edge,nx,0,nz);
                vertex(sign*b,top,0,edge,nx,0,nz);
                vertex(sign*b*.79f,top,face*s*.16f,edge,nx,0,nz);
            }
        }
        void build(){
            band(0,1.5f,0,.84f,0x7e8991,0);
            band(1.5f,2.7f,.84f,.58f,0x394756,0);
            band(2.7f,33,.58f,.53f,0,0);
            band(2.45f,2.86f,.71f,.71f,0xb58b53,0);
            for(int j=0;j<22;j++){
                float y=4.2f+j*.73f;
                band(y,y+.73f,.636f,.636f,j%2==0?0x32272a:0x463231,.26f);
            }
            for(float y:new float[]{4.2f,20.26f,30.4f,32.5f})
                band(y-.25f,y+.25f,.69f,.69f,0x956939,0);
            band(30.7f,32.4f,.66f,.69f,0x222e3a,0);
            band(32.75f,34.6f,.75f,.45f,0x637889,0);
            band(33,33.32f,.8f,.8f,0xd6b880,0);
            blade(34,35.4f,.45f,1.27f,.38f,.49f);
            blade(35.4f,37.7f,1.27f,1.57f,.49f,.43f);
            blade(37.7f,40,1.57f,1.01f,.43f,.29f);
            blade(40,SpearMotion.LENGTH,1.01f,0,.29f,0);
        }
    }

    private static float[] silver(float a){return new float[]{.76f,.9f,1,a};}
    private static float[] blueSteel(float a){return new float[]{.09f,.26f,.38f,a};}
    // Two tapered helices wind towards the steel socket. Only the weapon carries
    // this light; a miss cannot create a world-space impact or a golden cue.
    private static void coil(MatrixStack m,VertexConsumerProvider buffers,SpearClient.State st,float d){
        var ink=new HammerRender.Ink(m.peek(),buffers.getBuffer(RenderLayer.getEntityTranslucentEmissive(WHITE)));
        var r=st.rig;
        float charge=KatanaMotion.pulse(d,-8,-.65f,3);
        for(int strand=0;strand<2;strand++){
            Vector3f a=null,b=null;
            for(int i=0;i<=32;i++){
                float u=i/32f,angle=strand*3.14159f+u*8.7f+d*(st.stage==7?.61f:-.47f);
                var normal=r.rotation().transform(new Vector3f((float)Math.cos(angle),0,(float)Math.sin(angle)));
                float spread=(float)Math.sin(Math.PI*u);
                var p=r.point(18+u*24+charge*3).fma(1.62f+spread*(5.2f-3*charge),normal);
                var q=new Vector3f(p).fma((.15f+.72f*charge)*spread,normal);
                if(a!=null)ink.band(a,b,q,p,0x428cde,0xdafaff,charge*spread,charge*spread);
                a=p;b=q;
            }
        }
    }
    private static void wind(MatrixStack m,VertexConsumerProvider vcp,SpearClient.State st){
        float t=st.age(),d=t-beat(st.stage).hit();
        boolean finish=index(st.stage)==2 || finisher(st.stage);
        if(finisher(st.stage) && d>=-8 && d<3)coil(m,vcp,st,d);
        if(d<(st.stage==5 || st.stage==9?-7:-3.2f) || d>5)return;
        float fade=KatanaMotion.pulse(d,-3.2f,0,5);
        float spin=switch(st.stage){
            case 5 -> KatanaMotion.pulse(t,2.6f,5.9f,8.4f);
            case 9 -> KatanaMotion.pulse(t,3.5f,7.3f,10.4f);
            default -> 0;
        };
        var out=vcp.getBuffer(RenderLayer.getEntityTranslucentEmissive(WHITE));
        var tip=st.rig.point(SpearMotion.LENGTH);
        var clear=silver(0);
        if(st.stage==0 || st.stage==7){
            // Short axial streaks leave the point and the crosshair unobscured.
            float amount=KatanaMotion.pulse(d,-2.15f,-.18f,2.65f);
            if(amount<=0)return;
            for(int i=0;i<3;i++){
                float angle=i*2.094395f+.42f;
                var side=st.rig.rotation().transform(new Vector3f((float)Math.cos(angle),0,(float)Math.sin(angle)));
                var mid=new Vector3f(tip).fma(-4-i,st.rig.axis()).fma(1.9f+i*.42f,side);
                var rear=new Vector3f(mid).fma(-10-i*2,st.rig.axis());
                var front=new Vector3f(mid).fma(5+i,st.rig.axis());
                AIR.quadA(out,m,rear,new Vector3f(mid).fma(.65f,side),front,mid,
                        clear,silver(.9f*amount),clear,blueSteel(.8f*amount));
            }
            return;
        }
        // Reconstruct the cutting edge in the current root's frame.
        float alpha=Math.max(fade,.68f*spin);
        // Retain the cut after contact even when the next displayed frame is late.
        float span=spin>fade?1.22f:(index(st.stage)==1?2.05f:2.38f)+Math.min(1.45f,Math.max(0,d));
        float width=spin>fade?7:st.stage==5?5:finish?14:10;
        float ago=1-net.minecraft.client.MinecraftClient.getInstance().getTickDelta();
        span=Math.min(span,st.history.available(ago));
        if(span<.05f)return;
        var current=st.history.sample(ago);
        float raw=SpearClient.now()-st.start;
        Vector3f a=tip,b=st.rig.point(SpearMotion.LENGTH-width),rim=st.rig.point(41.95f);
        for(int i=1;i<=18;i++){
            float u=i/18f,delay=u*span;
            float at=SpearMotion.clock(st.stage,Math.max(0,raw-delay));
            var root=st.history.sample(ago+delay);
            float aim=Math.max(-27,Math.min(31,st.aim+root.pitch()-current.pitch()));
            float[] keys=st.keys(at,0,0,0,aim);
            if(st.crouched)keys[2]+=10;
            float hip=12+KatanaMotion.step(keys[12],1,0,1,st.crouched).drop();
            var past=SpearMotion.perform(keys,hip,st.depth,st.armor,st.stage,at);
            float yaw=(SpearMotion.turn(st.stage,at)-SpearMotion.turn(st.stage,t)+root.yaw()-current.yaw())*KatanaMotion.DEG;
            float dy=16*(SpearMotion.lift(st.stage,t)-SpearMotion.lift(st.stage,at));
            var c=past.point(SpearMotion.LENGTH).rotateY(yaw).add(root.inFrame(current,SpearMotion.turn(st.stage,t))).add(0,dy,0);
            var axis=new Vector3f(past.axis()).rotateY(yaw);
            var e=new Vector3f(c).fma(-width*(1-u),axis);
            var lip=new Vector3f(c).fma(-1.25f*(1-u),axis);
            float light=alpha*(1-u*u);
            AIR.quadA(out,m,rim,b,e,lip,blueSteel(.79f*light),clear,clear,blueSteel(.74f*light));
            AIR.quadA(out,m,a,rim,lip,c,silver(light),silver(.74f*light),silver(.7f*light),silver(light));
            if(i%6!=0){
                float gap=(1-u)*(finish?2.5f:1.6f);
                AIR.quadA(out,m,new Vector3f(a).fma(gap,st.rig.axis()),a,c,new Vector3f(c).fma(gap,axis),
                        clear,new float[]{.12f,.86f,1,.89f*light},silver(.76f*light),clear);
            }
            a=c;b=e;rim=lip;
        }
        if(!finish || d< -1.25f || d>2.7f)return;
        var dir=st.rig.axis();
        for(int j=0;j<6;j++){
            float angle=j*1.04719755f+(st.stage==5?d*.67f:0);
            var radial=st.rig.rotation().transform(new Vector3f((float)Math.cos(angle),0,(float)Math.sin(angle)));
            var outer=new Vector3f(tip).fma(2+j%3,radial);
            var start=new Vector3f(outer).fma(-17-j%3*4,dir);
            var end=new Vector3f(outer).fma(st.stage==2?21:25,dir);
            var color=silver(.65f*KatanaMotion.pulse(d,-1.25f,0,2.7f));
            AIR.quadA(out,m,start,new Vector3f(outer).fma(.56f,radial),end,outer,clear,color,clear,color);
        }
        if((st.stage==2 || st.stage==9) && d>0){
            float radius=2+14*KatanaMotion.smooth(d/2.7f);
            Vector3f center=new Vector3f(tip).fma(d*2,dir);
            for(int j=0;j<24;j++){
                if(j%6==0)continue;
                float f=j*.2617994f,g=f+.26f;
                var outerA=st.rig.rotation().transform(new Vector3f((float)Math.cos(f),0,(float)Math.sin(f)));
                var outerB=st.rig.rotation().transform(new Vector3f((float)Math.cos(g),0,(float)Math.sin(g)));
                var edge=silver(.55f*fade*(1-d/2.7f));
                AIR.quadA(out,m,new Vector3f(center).fma(radius,outerA),new Vector3f(center).fma(radius,outerB),
                        new Vector3f(center).fma(radius-1.5f,outerB),new Vector3f(center).fma(radius-1.5f,outerA),edge,edge,clear,clear);
            }
        }
    }
}
