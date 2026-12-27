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
import static com.lesha_top1972.basedefense.weapon.SpearSequence.beat;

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
        var mesh=new Mesh(buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE)),m.peek(),light,overlay);
        mesh.build();
        m.pop();
        if(st.stage>=0)wind(m,buffers,st);
        m.pop();
        return true;
    }

    // Faceted ash shaft, overlapping leather windings, steel ferrules and a diamond-section point.
    private record Mesh(VertexConsumer v,MatrixStack.Entry m,int light,int overlay) {
        void vertex(float x,float y,float z,int rgb,float nx,float ny,float nz){
            v.vertex(m.getPositionMatrix(),x,y,z).color(rgb>>16,rgb>>8&255,rgb&255,255)
             .texture(.5f,.5f).overlay(overlay).light(light).normal(m.getNormalMatrix(),nx,ny,nz).next();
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
    private static void wind(MatrixStack m,VertexConsumerProvider vcp,SpearClient.State st){
        float t=st.age(),d=t-beat(st.stage).hit();
        if(d< -2.8f || d>5)return;
        float fade=KatanaMotion.pulse(d,-2.8f,0,5);
        var out=AIR.translucent(vcp);
        var tip=st.rig.point(SpearMotion.LENGTH);
        var clear=silver(0);
        if(st.stage==1){
            // Resample the last two ticks of the actual swing rather than drawing a fixed half-circle.
            Vector3f a=tip,b=st.rig.point(37);
            for(int i=1;i<=14;i++){
                float u=i/14f;
                var rig=SpearMotion.solve(st.keys(t-u*2.35f,0,0,0,0),12,0,0);
                var c=rig.point(43.2f);var e=rig.point(37+u*6);
                AIR.quadA(out,m,a,b,e,c,silver(.67f*fade*(1-u)),clear,clear,silver(.5f*fade*(1-u)));
                a=c;b=e;
            }
            return;
        }
        var dir=st.rig.axis();
        for(int j=0;j<6;j++){
            float angle=j*1.04719755f;
            var radial=st.rig.rotation().transform(new Vector3f((float)Math.cos(angle),0,(float)Math.sin(angle)));
            var outer=new Vector3f(tip).fma(2+j%3,radial);
            var start=new Vector3f(outer).fma(-17-j%3*4,dir);
            var end=new Vector3f(outer).fma(st.stage==2?21:13,dir);
            var color=silver(.65f*fade);
            AIR.quadA(out,m,start,new Vector3f(outer).fma(.56f,radial),end,outer,clear,color,clear,color);
        }
        if(st.stage==2 && d>0){
            float radius=2+14*KatanaMotion.smooth(d/5);
            Vector3f center=new Vector3f(tip).fma(d*2,dir);
            for(int j=0;j<24;j++){
                if(j%6==0)continue;
                float f=j*.2617994f,g=f+.26f;
                var a=st.rig.rotation().transform(new Vector3f((float)Math.cos(f),0,(float)Math.sin(f)));
                var b=st.rig.rotation().transform(new Vector3f((float)Math.cos(g),0,(float)Math.sin(g)));
                var edge=silver(.55f*fade);
                AIR.quadA(out,m,new Vector3f(center).fma(radius,a),new Vector3f(center).fma(radius,b),
                        new Vector3f(center).fma(radius-1.5f,b),new Vector3f(center).fma(radius-1.5f,a),edge,edge,clear,clear);
            }
        }
    }
}
