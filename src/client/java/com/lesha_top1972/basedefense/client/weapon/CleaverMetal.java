package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.Basedefense;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Matrix3f;

/** Raised taper, ferrules and indexed brass details in weapon-local pixels. */
final class CleaverMetal {
    private static final Identifier WHITE=new Identifier(Basedefense.MOD_ID,"textures/fx/skill_white.png");
    private static final float[][] EDGE={{4.5f,1.05f},{7,1.16f},{10,1.43f},{13,1.81f},{15,2.05f},
            {16,2.08f},{17,1.92f},{18,1.65f},{18.5f,1.4f},{19,.82f},{19.5f,-.14f}};
    private static final float[] X=new float[25],Z=new float[25];
    static {
        for(int i=0;i<=24;i++) {
            X[i]=(float)Math.cos(i*Math.PI/12);
            Z[i]=(float)Math.sin(i*Math.PI/12);
        }
    }
    private CleaverMetal() {}

    static void drum(MatrixStack m,VertexConsumerProvider buffers,int light,int overlay) {
        drumMesh(m.peek().getPositionMatrix(),m.peek().getNormalMatrix(),buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE)),light,overlay);
    }

    static void drumMesh(Matrix4f pos,Matrix3f normal,VertexConsumer v,int light,int overlay) {
        ring(v,pos,normal,-.91f,.99f,.99f,.12f,0xb48145,light,overlay);
        ring(v,pos,normal,.91f,.99f,.99f,.12f,0xc69454,light,overlay);
        for(int i=0;i<24;i+=4) {
            var offset=new Matrix4f(pos).translate(X[i]*.956f,0,Z[i]*.956f);
            ring(v,offset,normal,0,.084f,.084f,i==0?1.27f:.79f,i==0?0xe7aa54:0x977449,light,overlay);
        }
    }

    static void body(MatrixStack m,VertexConsumerProvider buffers,int light,int overlay,boolean third,float heat) {
        bodyMesh(m.peek().getPositionMatrix(),m.peek().getNormalMatrix(),buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE)),light,overlay,third,heat);
    }

    static void bodyMesh(Matrix4f pos,Matrix3f normal,VertexConsumer v,int light,int overlay,boolean third,float heat) {
        ring(v,pos,normal,.46f,.66f,.55f,.26f,0xe1ae6c,light,overlay);
        ring(v,pos,normal,-.15f,.59f,.49f,.14f,0x6f4930,light,overlay);
        ring(v,pos,normal,third?-4.18f:-7.74f,.66f,.56f,.23f,0xc88c47,light,overlay);
        int steel=0xc8c4b6+(int)(heat*44)*65536-(int)(heat*55)*256-(int)(heat*100);
        for(int i=1;i<EDGE.length;i++) {
            for(int side=-1;side<=1;side+=2) {
                for(int j=0;j<4;j++) {
                    int n=i-(j==0||j==3?1:0);
                    boolean ridge=j>=2;
                    float bevel=n==EDGE.length-1?.06f:.33f;
                    float x=EDGE[n][1]+(ridge?-bevel:.05f);
                    float z=side*(ridge?bevel*.58f:0);
                    int c=ridge?steel:0xffebbd;
                    v.vertex(pos,x,EDGE[n][0],z).color(c>>16,c>>8&255,c&255,255)
                            .texture(.5f,.5f).overlay(overlay).light(light)
                            .normal(normal,.48f,.03f,.876f*side).next();
                }
            }
        }
    }

    private static void ring(VertexConsumer v,Matrix4f pos,Matrix3f normal,float y,float rx,float rz,float height,int color,int light,int overlay) {
        for(int i=0;i<24;i++) for(int j=0;j<4;j++) {
            int k=i+(j==1||j==2?1:0);
            v.vertex(pos,X[k]*rx,y+(j<2?-.5f:.5f)*height,Z[k]*rz)
                .color(color>>16,color>>8&255,color&255,255).texture(.5f,.5f).overlay(overlay)
                .light(light).normal(normal,X[k],0,Z[k]).next();
        }
    }
}
