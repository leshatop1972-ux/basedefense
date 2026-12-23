package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.client.weapon.fp.FpFx;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import org.joml.Vector3f;

/**
 * Светящиеся эффекты навыков: кольцо на земле и ауры, значок «!!» над головой, шлейф и вспышка кулака.
 * Слой «глаз» (складывает цвет, без глубины); у каждой ленты рисуем обе стороны, чтобы не пропадала с обратного ракурса.
 */
final class SkillFx {

    private static final FpFx FX = new FpFx(new Identifier(Basedefense.MOD_ID, "textures/fx/skill_white.png"), 0.5f, 0.5f);
    private static final float[] OFF = {0f, 0f, 0f};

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
     * Кольцо и (у «Блок‑Тремора») языки ауры вокруг игрока. Матрица — пространство сущности: ноги в нуле, y вверх.
     */
    static void ground(boolean aura, int rgb, float w, float time, MatrixStack m, VertexConsumerProvider vcp) {
        if (w <= 0.02f) {
            return;
        }
        VertexConsumer vc = FX.buffer(vcp);
        float pulse = 0.8f + 0.2f * (float) Math.sin(time * 0.35f);
        float k = w * pulse;
        float r = aura ? 1.0f : 0.8f;
        m.push();
        band(vc, m, r * 0.45f, r * 0.9f, 0f, 0.35f * k, rgb, 0.025f);
        band(vc, m, r * 0.9f, r * 1.05f, 0.9f * k, 0.9f * k, rgb, 0.03f);
        band(vc, m, r * 1.05f, r * 1.3f, 0.5f * k, 0f, rgb, 0.025f);
        if (aura) {
            int n = 14;
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n + time * 0.03;
                float h = (1.1f + 0.35f * (float) Math.sin(time * 0.22 + i * 1.9)) * w;
                float rad = 0.8f + 0.08f * (float) Math.sin(time * 0.3 + i);
                float cx = (float) Math.cos(a) * rad;
                float cz = (float) Math.sin(a) * rad;
                float tx = -(float) Math.sin(a) * 0.07f;
                float tz = (float) Math.cos(a) * 0.07f;
                quad2(vc, m, new Vector3f(cx - tx, 0.03f, cz - tz), new Vector3f(cx + tx, 0.03f, cz + tz),
                        new Vector3f(cx + tx * 0.2f, h, cz + tz * 0.2f), new Vector3f(cx - tx * 0.2f, h, cz - tz * 0.2f),
                        col(rgb, 0.75f * k), col(rgb, 0.75f * k), OFF, OFF);
            }
        }
        m.pop();
    }

    /** Красное «!!» над головой при приёме удара (t — тики контратаки, 0..10). Матрица — пространство сущности. */
    static void alert(LivingEntity e, float t, MatrixStack m, VertexConsumerProvider vcp) {
        if (t < 0f || t > 10f) {
            return;
        }
        float fade = Math.min(1f, (10f - t) / 4f);
        float pop = 1f + 0.7f * Math.max(0f, 1f - t / 3f);
        MinecraftClient mc = MinecraftClient.getInstance();
        VertexConsumer vc = FX.buffer(vcp);
        float s = 0.045f * pop;
        m.push();
        m.translate(0.0, e.getHeight() + 0.5, 0.0);
        m.multiply(mc.getEntityRenderDispatcher().getRotation());
        m.scale(-s, -s, s);
        float[] hot = {1f * fade, 0.12f * fade, 0.08f * fade};
        float[] dim = {0.6f * fade, 0.05f * fade, 0.03f * fade};
        for (float cx : new float[]{-3.4f, 3.4f}) {
            quad2(vc, m, new Vector3f(cx - 1.5f, -10f, 0f), new Vector3f(cx + 1.5f, -10f, 0f), new Vector3f(cx + 0.8f, -3f, 0f),
                    new Vector3f(cx - 0.8f, -3f, 0f), hot, hot, dim, dim);
            quad2(vc, m, new Vector3f(cx - 1.1f, -1.8f, 0f), new Vector3f(cx + 1.1f, -1.8f, 0f), new Vector3f(cx + 1.1f, 0.4f, 0f),
                    new Vector3f(cx - 1.1f, 0.4f, 0f), hot, hot, hot, hot);
        }
        m.pop();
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
        float x = 1f - age / 3.5f;
        return x <= 0f ? 0f : x * x * 0.9f;
    }

    /** Вспышка удара: три скрещённые звезды в точке p (px). g — яркость 0..1. */
    static void burst(Vector3f p, float size, float g, int rgb, MatrixStack m, VertexConsumerProvider vcp) {
        if (g <= 0.01f) {
            return;
        }
        VertexConsumer vc = FX.buffer(vcp);
        float[] hot = col(rgb, g);
        Vector3f[][] planes = {{new Vector3f(1, 0, 0), new Vector3f(0, 1, 0)}, {new Vector3f(1, 0, 0), new Vector3f(0, 0, 1)},
                {new Vector3f(0, 1, 0), new Vector3f(0, 0, 1)}};
        for (Vector3f[] pl : planes) {
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                Vector3f d = new Vector3f(pl[0]).mul((float) Math.cos(a)).add(new Vector3f(pl[1]).mul((float) Math.sin(a)));
                Vector3f side = new Vector3f(pl[0]).mul(-(float) Math.sin(a)).add(new Vector3f(pl[1]).mul((float) Math.cos(a)));
                float len = size * (i % 2 == 0 ? 1f : 0.55f);
                Vector3f tip = new Vector3f(p).add(new Vector3f(d).mul(len));
                Vector3f w = new Vector3f(side).mul(size * 0.1f);
                quad2(vc, m, new Vector3f(p).sub(w), tip, tip, new Vector3f(p).add(w), hot, OFF, OFF, hot);
            }
        }
    }
}
