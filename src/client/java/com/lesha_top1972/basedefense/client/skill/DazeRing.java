package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.Basedefense;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

/** Camera-facing mark attached to the stunned mob's chest. */
final class DazeRing {
    private static final Identifier WHITE = new Identifier(Basedefense.MOD_ID,"textures/fx/skill_white.png");
    private static final int N = 48;
    private static final float[] X = new float[N], Y = new float[N];
    static {
        for (int i=0;i<N;i++) {
            X[i]=(float)Math.cos(i*2*Math.PI/N);
            Y[i]=(float)Math.sin(i*2*Math.PI/N);
        }
    }
    private DazeRing() {}

    static void render(LivingEntity mob, MatrixStack m, VertexConsumerProvider buffers,
                       double x, double y, double z, float delta) {
        double chest=mob.getHeight()*.55;
        y+=chest;
        double distance=Math.sqrt(x*x+y*y+z*z);
        if (distance<.3) return;

        // Pull the plane out of the model along the sight line. Scaling by
        // the same factor keeps it centred and the same apparent diameter.
        double front=Math.min(.82,Math.min((mob.getWidth()*.7+.07)/Math.max(Math.abs(x),Math.abs(z)),
                (chest+.06)/Math.abs(y)));
        float time=mob.age+delta;
        float radius=Math.min(.58f,Math.max(.13f,Math.min(mob.getWidth()*.44f,mob.getHeight()*.22f)));
        float scale=(float)(Math.min(radius,distance*.19)*(1-front)*(1+.04*Math.sin(time*.32)));
        m.push();
        m.translate(-x*front,chest-y*front,-z*front);
        m.multiply(MinecraftClient.getInstance().getEntityRenderDispatcher().getRotation());
        m.scale(scale,scale,scale);
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(time*2.5f));
        VertexConsumer vc=buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE));
        var entry=m.peek();
        for (int i=0;i<N;i++) {
            band(vc,entry,i,.74f,.80f,0x593920);
            band(vc,entry,i,.80f,.96f,0xffe6b4);
            band(vc,entry,i,.96f,1.02f,0x593920);
            if (i%12<5) band(vc,entry,i,1.10f,1.17f,0xf5cb8d);
        }
        m.pop();
    }

    private static void band(VertexConsumer vc, MatrixStack.Entry entry, int i, float inner, float outer, int rgb) {
        int next=(i+1)%N;
        point(vc,entry,i,inner,rgb);
        point(vc,entry,i,outer,rgb);
        point(vc,entry,next,outer,rgb);
        point(vc,entry,next,inner,rgb);
    }

    private static void point(VertexConsumer vc, MatrixStack.Entry entry, int i, float radius, int rgb) {
        vc.vertex(entry.getPositionMatrix(),X[i]*radius,Y[i]*radius,0)
                .color(rgb>>16,(rgb>>8)&255,rgb&255,255).texture(.5f,.5f)
                .overlay(OverlayTexture.DEFAULT_UV).light(0xf000f0)
                .normal(entry.getNormalMatrix(),0,0,1).next();
    }
}
