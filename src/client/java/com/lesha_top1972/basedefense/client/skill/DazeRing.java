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
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.RotationAxis;

/** Camera-facing mark attached to the stunned mob's chest. */
final class DazeRing {
    private static final Identifier WHITE = new Identifier(Basedefense.MOD_ID,"textures/fx/skill_white.png");
    private static final Text LABEL = Text.literal("ОГЛУШЕНИЕ").formatted(Formatting.BOLD);
    private static final int N = 32;
    private static final float[] X = new float[N], Y = new float[N];
    static {
        for (int i=0;i<N;i++) {
            double angle=i*2*Math.PI/N;
            X[i]=(float)Math.cos(angle);
            Y[i]=(float)Math.sin(angle);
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
        var client=MinecraftClient.getInstance();
        var font=client.textRenderer;
        float half=font.getWidth(LABEL)*.5f;
        float width=Math.max(.44f,Math.min(1.45f,mob.getHeight()*.45f+mob.getWidth()*.18f));
        // Limit the lettering to a small part of the view even at point-blank range.
        float scale=(float)(Math.min(width,distance*.46)*(1-front)/(2*half));
        m.push();
        m.translate(-x*front,chest-y*front,-z*front);
        m.multiply(client.getEntityRenderDispatcher().getRotation());
        m.scale(-scale,-scale,scale);
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-4));
        var vc=buffers.getBuffer(RenderLayer.getEntityTranslucent(WHITE));
        var entry=m.peek();
        float pulse=(float)Math.sin(time*.29f);
        // Soft, uneven burnt-amber silhouette. Keep all motion outside the letters.
        for (int i=0;i<N;i++) {
            int j=(i+1)%N;
            float a=1.47f+.08f*(i%3)+.035f*pulse;
            float b=1.47f+.08f*(j%3)+.035f*pulse;
            point(vc,entry,0,0,0,0x190e08,250);
            point(vc,entry,X[i]*half,Y[i]*9,0,0x351908,230);
            point(vc,entry,X[j]*half,Y[j]*9,0,0x351908,230);
            point(vc,entry,0,0,0,0x190e08,250);
            point(vc,entry,X[i]*half,Y[i]*9,0,0x351908,230);
            point(vc,entry,X[i]*half*a,Y[i]*15*a,0,0xc67a16,0);
            point(vc,entry,X[j]*half*b,Y[j]*15*b,0,0xc67a16,0);
            point(vc,entry,X[j]*half,Y[j]*9,0,0x351908,230);
        }
        for (int i=0;i<N;i++) {
            float phase=time*.042f+i*.618034f;
            phase-=(float)Math.floor(phase);
            int alpha=(int)(245*4*phase*(1-phase));
            float dx=X[i], dy=Y[i];
            float x0=dx*(half-3+phase*12), y0=dy*(8+phase*9);
            float length=(i%3==0?10:4)*(1-phase*.7f);
            float thickness=i%3==0?1.1f:.65f;
            point(vc,entry,x0-dx*2,y0-dy*2,.2f,0xeb971b,0);
            point(vc,entry,x0-dy*thickness,y0+dx*thickness,.2f,0xffefad,alpha);
            point(vc,entry,x0+dx*length,y0+dy*length,.2f,0xffbb35,0);
            point(vc,entry,x0+dy*thickness,y0-dx*thickness,.2f,0xffd05d,alpha);
        }
        m.translate(0,0,.6f);
        font.drawWithOutline(LABEL.asOrderedText(),-half,-4,0xffffdc8b,0xff391b0b,
                m.peek().getPositionMatrix(),buffers,0xf000f0);
        m.pop();
    }

    private static void point(VertexConsumer vc, MatrixStack.Entry entry, float x, float y, float z, int rgb, int alpha) {
        vc.vertex(entry.getPositionMatrix(),x,y,z)
                .color(rgb>>16,(rgb>>8)&255,rgb&255,alpha).texture(.5f,.5f)
                .overlay(OverlayTexture.DEFAULT_UV).light(0xf000f0)
                .normal(entry.getNormalMatrix(),0,0,1).next();
    }
}
