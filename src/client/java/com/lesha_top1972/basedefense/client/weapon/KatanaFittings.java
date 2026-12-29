package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.weapon.KatanaVariant;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Matrix3f;

/** Turned metalwork in local blade coordinates. Positive Z faces the belt when seated. */
final class KatanaFittings {
    private static final Identifier WHITE=new Identifier(Basedefense.MOD_ID,"textures/fx/skill_white.png");
    private static final int N=12;
    private static final float[] X=new float[N+1], Z=new float[N+1];
    static {
        for(int i=0;i<=N;i++) {
            X[i]=(float)Math.cos(2*Math.PI*i/N);
            Z[i]=(float)Math.sin(2*Math.PI*i/N);
        }
    }
    private KatanaFittings() {}

    static void draw(KatanaVariant variant,boolean sheath,boolean third,MatrixStack m,
                     VertexConsumerProvider buffers,int light,int overlay) {
        emit(variant,sheath,third,m.peek().getPositionMatrix(),m.peek().getNormalMatrix(),buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE)),light,overlay);
    }

    static void emit(KatanaVariant variant,boolean sheath,boolean third,Matrix4f pos,Matrix3f normal,
                     VertexConsumer v,int light,int overlay) {
        int metal=switch(variant) {
            case BASE -> 0xc89455;
            case REFINED -> 0xe8d7ad;
            case ANCIENT -> 0xc397f2;
        };
        int cord=switch(variant) {
            case BASE -> 0x692f25;
            case REFINED -> 0x20545e;
            case ANCIENT -> 0x522775;
        };
        float w=switch(variant) {case BASE -> .96f; case REFINED -> .89f; case ANCIENT -> 1.01f;};
        float bend=switch(variant) {case BASE -> .8f; case REFINED -> 1; case ANCIENT -> .66f;};
        if(sheath) {
            band(v,pos,normal,.04f,2.65f,0,w+.04f,.51f,.34f,metal,light,overlay);
            band(v,pos,normal,.02f,3.1f,0,w,.49f,.14f,metal,light,overlay);
            if(third) band(v,pos,normal,0,5.35f,1.12f,.64f,1.12f,1.25f,0x392737,light,overlay);
            for(int i=0;i<5;i++)
                band(v,pos,normal,0,4.65f+.37f*i,0,w,.56f,.31f,i==0||i==4?metal:cord,light,overlay);
            band(v,pos,normal,-bend+.1f,15.9f,0,w-.11f,.49f,.42f,metal,light,overlay);
            band(v,pos,normal,-bend+.12f,15.44f,0,w-.11f,.48f,.13f,metal,light,overlay);
        } else {
            if (third) bevel(v,pos,normal,variant,bend,light,overlay);
            band(v,pos,normal,0,-4.45f,0,.7f,.54f,.23f,metal,light,overlay);
            band(v,pos,normal,0,1.59f,0,.73f,.56f,.2f,metal,light,overlay);
            // Raised bevel following the silhouette of each tsuba.
            float rx=variant.ancient?1.72f:variant==KatanaVariant.BASE?1.64f:1.38f;
            float rz=variant.ancient?1.52f:variant==KatanaVariant.BASE?1.4f:1.26f;
            band(v,pos,normal,0,2.18f,0,rx,rz,.14f,metal,light,overlay);
        }
    }

    // Raised cutting bevel on both sides, following the same quadratic sori
    // and kissaki profile as the textured core. Keep a little light at night.
    private static void bevel(VertexConsumer v,Matrix4f pos,Matrix3f normal,KatanaVariant variant,
                              float bend,int light,int overlay) {
        float root=variant.ancient?1.3f:variant==KatanaVariant.BASE?1.2f:1.06f;
        float end=variant.ancient?.94f:variant==KatanaVariant.BASE?.86f:.76f;
        int steel=variant.ancient?0xe3c1ff:variant==KatanaVariant.BASE?0xd2e1ed:0xfff1d1;
        int lit=LightmapTextureManager.pack(Math.max(10,LightmapTextureManager.getBlockLightCoordinates(light)),
                LightmapTextureManager.getSkyLightCoordinates(light));
        for(int i=0;i<24;i++) {
            for(int side=-1;side<=1;side+=2) {
                for(int j=0;j<4;j++) {
                    int idx=i+(j==1||j==2?1:0);
                    float s=idx<18?1+10.5f*idx/18:11.5f+2.1f*(idx-18)/6;
                    float t=s/13.6f;
                    float w=root+(end-root)*Math.min(1,s/11.5f);
                    float taper=idx<=18?1:(float)Math.sqrt(1-Math.pow((idx-18)/6.0,1.6));
                    boolean ridge=j>=2;
                    float offset=w*((ridge?.83f:1.025f)*taper-.45f);
                    float x=-bend*t*t+offset;
                    float y=2.4f+s+offset*2*bend*t/13.6f;
                    float z=ridge?side*.072f*(1-.35f*t)*taper:0;
                    int c=ridge?steel:0xfff9ee;
                    v.vertex(pos,x,y,z).color(c>>16,(c>>8)&255,c&255,255)
                            .texture(.5f,.5f).overlay(overlay).light(lit)
                            .normal(normal,.32f,.04f,.946f*side).next();
                }
            }
        }
    }

    private static void band(VertexConsumer v,Matrix4f pos,Matrix3f normal,float x,float y,float z,
                             float rx,float rz,float width,int color,int light,int overlay) {
        for(int i=0;i<N;i++) {
            for(int k=0;k<4;k++) {
                int j=i+(k==1||k==2?1:0);
                float dy=(k<2?-.5f:.5f)*width;
                float nx=X[j]*rz, nz=Z[j]*rx;
                float inv=1/(float)Math.sqrt(nx*nx+nz*nz);
                v.vertex(pos,x+rx*X[j],y+dy,z+rz*Z[j])
                        .color(color>>16,(color>>8)&255,color&255,255).texture(.5f,.5f)
                        .overlay(overlay).light(light).normal(normal,nx*inv,0,nz*inv).next();
            }
        }
    }
}
