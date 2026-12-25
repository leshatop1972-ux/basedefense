package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.client.weapon.fp.FpFx;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Vector3f;

/** Тонкая отметка стойки и короткий след на разгоне. */
final class SkillFx {

    private static final FpFx FX = new FpFx(new Identifier(Basedefense.MOD_ID, "textures/fx/skill_white.png"), 0.5f, 0.5f);

    private SkillFx() {
    }

    private static float[] col(int rgb, float k) {
        return new float[]{((rgb >> 16) & 255) / 255f * k, ((rgb >> 8) & 255) / 255f * k, (rgb & 255) / 255f * k};
    }

    /** Лента с обеих сторон. */
    private static void quad2(VertexConsumer vc, MatrixStack m, Vector3f a, Vector3f b, Vector3f c, Vector3f d,
                              float[] ca, float[] cb, float[] cc, float[] cd) {
        FX.quad(vc, m, a, b, c, d, ca, cb, cc, cd);
        FX.quad(vc, m, d, c, b, a, cd, cc, cb, ca);
    }

    /** Кольцевая полоса между радиусами r0 и r1 на высоте y. */
    private static void band(VertexConsumer vc, MatrixStack m, float r0, float r1, float k0, float k1, int rgb, float y) {
        int n = 32;
        float[] c0 = col(rgb, k0);
        float[] c1 = col(rgb, k1);
        for (int i = 0; i < n; i++) {
            double a0 = i * Math.PI * 2 / n;
            double a1 = (i + 1) * Math.PI * 2 / n;
            Vector3f p0 = new Vector3f((float) Math.cos(a0) * r0, y, (float) Math.sin(a0) * r0);
            Vector3f p1 = new Vector3f((float) Math.cos(a0) * r1, y, (float) Math.sin(a0) * r1);
            Vector3f p2 = new Vector3f((float) Math.cos(a1) * r1, y, (float) Math.sin(a1) * r1);
            Vector3f p3 = new Vector3f((float) Math.cos(a1) * r0, y, (float) Math.sin(a1) * r0);
            quad2(vc, m, p0, p1, p2, p3, c0, c1, c1, c0);
        }
    }

    /**
     * Метка стойки вокруг игрока. Матрица — пространство сущности: ноги в нуле, y вверх.
     */
    static void ground(boolean aura, int rgb, float w, float time, MatrixStack m, VertexConsumerProvider vcp) {
        if (w <= 0.02f) {
            return;
        }
        VertexConsumer vc = FX.buffer(vcp);
        float r = aura ? .63f : .56f;
        float k = w * (.14f + .016f * (float)Math.sin(time * .23));
        band(vc, m, r-.044f, r, 0, k, rgb, .025f);
        band(vc, m, r, r+.025f, k, 0, rgb, .025f);
    }

    /** Шлейф кулака: ленты между соседними отметками {время, кулак xyz, основание xyz}. Матрица — пространство модели в px. */
    static void ribbon(Iterable<float[]> trail, float now, int rgb, MatrixStack m, VertexConsumerProvider vcp) {
        VertexConsumer vc = FX.buffer(vcp);
        float[] prev = null;
        for (float[] e : trail) {
            if (prev != null) {
                float k0 = fade(now - prev[0]);
                float k1 = fade(now - e[0]);
                if (k0 > 0.001f || k1 > 0.001f) {
                    quad2(vc, m, new Vector3f(prev[1], prev[2], prev[3]), new Vector3f(prev[4], prev[5], prev[6]),
                            new Vector3f(e[4], e[5], e[6]), new Vector3f(e[1], e[2], e[3]),
                            col(rgb, k0), col(rgb, k0 * 0.25f), col(rgb, k1 * 0.25f), col(rgb, k1));
                }
            }
            prev = e;
        }
    }

    private static float fade(float age) {
        float x = 1f - age / 1.5f;
        return x <= 0f ? 0f : x * x * .17f;
    }
}
