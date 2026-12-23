package com.lesha_top1972.basedefense.client.skill;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerModelPart;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Блочная рука игрока из двух брусков — плечо и предплечье — со скином игрока и сгибом в локте (как обычная рука
 * Minecraft, только локоть гнётся). Локоть ищется по двум костям с подсказкой, куда ему смотреть.
 * Та же математика — в tools/box_arm.py (превью); правь оба файла вместе.
 */
final class BlockyArm {

    /** px: над плечом, плечо → локоть, локоть → конец кулака. Строки скина руки: 0..6 плечо, 6..12 предплечье. */
    static final float CAP = 2.0f;
    static final float UP = 4.0f;
    static final float FORE = 6.0f;
    private static final float STRETCH_MAX = 1.3f;
    private static final int[][] CR = {{1, 1}, {1, -1}, {-1, -1}, {-1, 1}};

    /** Решение руки: плечо, локоть, конец кулака. */
    static final class Sol {
        final Vector3f s = new Vector3f();
        final Vector3f e = new Vector3f();
        final Vector3f t = new Vector3f();
        boolean valid;
    }

    private BlockyArm() {
    }

    private static Vector3f perp(Vector3f v, Vector3f u, Vector3f fallback) {
        Vector3f p = new Vector3f(v).sub(new Vector3f(u).mul(v.dot(u)));
        if (p.lengthSquared() < 1e-8f) {
            p.set(fallback).sub(new Vector3f(u).mul(fallback.dot(u)));
            if (p.lengthSquared() < 1e-8f) {
                p.set(u).cross(0f, 0f, 1f);
                if (p.lengthSquared() < 1e-8f) {
                    p.set(u).cross(1f, 0f, 0f);
                }
            }
        }
        return p.normalize();
    }

    /**
     * @param shoulder плечевой сустав
     * @param tip      куда должен дотянуться конец кулака
     * @param pole     куда смотрит локоть
     * @param unit     длина 1 px
     * @param lm       множитель длины костей
     */
    static Sol solve(Vector3f shoulder, Vector3f tip, Vector3f pole, float unit, float lm, Sol out) {
        float a0 = UP * lm * unit;
        float b0 = FORE * lm * unit;
        Vector3f d = new Vector3f(tip).sub(shoulder);
        float dist = Math.max(1e-5f, d.length());
        float k = Math.min(STRETCH_MAX, Math.max(1f, dist / ((a0 + b0) * 0.995f)));
        float a = a0 * k;
        float b = b0 * k;
        float dc = Math.max(Math.abs(a - b) + 1e-4f, Math.min(dist, (a + b) * 0.999f));
        Vector3f dn = new Vector3f(d).div(dist);
        float ca = Math.max(-1f, Math.min(1f, (a * a + dc * dc - b * b) / (2f * a * dc)));
        float sa = (float) Math.sqrt(Math.max(0f, 1f - ca * ca));
        Vector3f p = perp(pole, dn, new Vector3f(0f, -1f, 0f));
        out.s.set(shoulder);
        out.e.set(shoulder).add(new Vector3f(dn).mul(a * ca)).add(p.mul(a * sa));
        out.t.set(tip);
        out.valid = true;
        return out;
    }

    private static Vector3f[] flat(Vector3f c, Vector3f u, Vector3f s, float hw, float hd) {
        Vector3f t = new Vector3f(u).cross(s);
        Vector3f[] r = new Vector3f[4];
        for (int i = 0; i < 4; i++) {
            r[i] = new Vector3f(c).add(new Vector3f(s).mul(hw * CR[i][0])).add(new Vector3f(t).mul(hd * CR[i][1]));
        }
        return r;
    }

    /**
     * Один слой скина.
     *
     * @param outer  «наружу от тела»
     * @param wscale толщина (доля от обычной), infl — прибавка px (рукав второго слоя)
     */
    static void render(Sol sol, Vector3f outer, float unit, boolean right, boolean slim, float wscale, float infl, float lm,
                       boolean sleeve, MatrixStack matrices, VertexConsumer vc, int light, int overlay) {
        if (!sol.valid) {
            return;
        }
        Vector3f u1 = new Vector3f(sol.e).sub(sol.s).normalize();
        Vector3f fv = new Vector3f(sol.t).sub(sol.e);
        float fl = fv.length();
        Vector3f u2 = new Vector3f(fv).normalize();
        Vector3f s1 = perp(outer, u1, new Vector3f(1f, 0f, 0f));
        Vector3f s2 = new Quaternionf().rotationTo(u1, u2).transform(new Vector3f(s1));
        float hw = ((slim ? 1.5f : 2f) * wscale + infl) * unit;
        float hd = (2f * wscale + infl) * unit;
        float theta = (float) Math.acos(Math.max(-1f, Math.min(1f, u1.dot(u2))));
        float ext = Math.min(hw * (float) Math.tan(Math.min(theta, 2.4f) * 0.5f), hw * 1.5f);   // добавка у локтя: прячет щель снаружи сгиба
        Vector3f[][] rings = new Vector3f[5][];
        float[] rows = {0f, 6f, 6.5f, 6.5f, 12f};
        rings[0] = flat(new Vector3f(sol.s).sub(new Vector3f(u1).mul(CAP * lm * unit)), u1, s1, hw, hd);
        rings[1] = flat(sol.e, u1, s1, hw, hd);
        rings[2] = flat(new Vector3f(sol.e).sub(new Vector3f(u2).mul(ext)), u2, s2, hw, hd);
        rings[3] = flat(sol.e, u2, s2, hw, hd);
        rings[4] = flat(new Vector3f(sol.e).add(new Vector3f(u2).mul(fl)), u2, s2, hw, hd);
        int[][] segs = {{0, 1}, {2, 3}, {3, 4}};

        int w = slim ? 3 : 4;
        int bx;
        int by;
        if (right) {
            bx = 40;
            by = sleeve ? 32 : 16;
        } else {
            bx = sleeve ? 48 : 32;
            by = 48;
        }
        int[] first = {bx, bx + 4};
        int[] front = {bx + 4, bx + 4 + w};
        int[] third = {bx + 4 + w, bx + 8 + w};
        int[] backC = {bx + 8 + w, bx + 8 + 2 * w};
        int[][] cols = right ? new int[][]{first, front, third, backC} : new int[][]{third, backC, first, front};
        Matrix4f pos = matrices.peek().getPositionMatrix();
        Matrix3f nrm = matrices.peek().getNormalMatrix();
        Vector3f n = new Vector3f();
        Vector3f mid = new Vector3f();
        for (int[] sg : segs) {
            Vector3f[] a = rings[sg[0]];
            Vector3f[] b = rings[sg[1]];
            mid.zero();
            for (int i = 0; i < 4; i++) {
                mid.add(a[i]).add(b[i]);
            }
            mid.div(8f);
            for (int i = 0; i < 4; i++) {
                int i2 = (i + 1) % 4;
                n.set(a[i]).add(a[i2]).add(b[i2]).add(b[i]).div(4f).sub(mid);
                if (n.lengthSquared() > 1e-10f) {
                    n.normalize();
                } else {
                    n.set(0f, 1f, 0f);
                }
                float c0 = cols[i][0] / 64f;
                float c1 = cols[i][1] / 64f;
                float va = (by + 4 + rows[sg[0]]) / 64f;
                float vb = (by + 4 + rows[sg[1]]) / 64f;
                vertex(vc, pos, nrm, a[i], c0, va, n, light, overlay);
                vertex(vc, pos, nrm, a[i2], c1, va, n, light, overlay);
                vertex(vc, pos, nrm, b[i2], c1, vb, n, light, overlay);
                vertex(vc, pos, nrm, b[i], c0, vb, n, light, overlay);
            }
        }
        // торцы: верх плеча и конец кулака
        Vector3f[] a = rings[0];
        n.set(u1).negate();
        float y0 = by / 64f;
        float y1 = (by + 4) / 64f;
        vertex(vc, pos, nrm, a[0], (bx + 4) / 64f, y0, n, light, overlay);
        vertex(vc, pos, nrm, a[3], (bx + 4 + w) / 64f, y0, n, light, overlay);
        vertex(vc, pos, nrm, a[2], (bx + 4 + w) / 64f, y1, n, light, overlay);
        vertex(vc, pos, nrm, a[1], (bx + 4) / 64f, y1, n, light, overlay);
        Vector3f[] b = rings[4];
        n.set(u2);
        vertex(vc, pos, nrm, b[0], (bx + 4 + w) / 64f, y0, n, light, overlay);
        vertex(vc, pos, nrm, b[1], (bx + 4 + 2 * w) / 64f, y0, n, light, overlay);
        vertex(vc, pos, nrm, b[2], (bx + 4 + 2 * w) / 64f, y1, n, light, overlay);
        vertex(vc, pos, nrm, b[3], (bx + 4 + w) / 64f, y1, n, light, overlay);
    }

    private static void vertex(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, Vector3f p, float u, float v, Vector3f n,
                               int light, int overlay) {
        vc.vertex(pos, p.x, p.y, p.z).color(255, 255, 255, 255).texture(u, v).overlay(overlay).light(light)
                .normal(nrm, n.x, n.y, n.z).next();
    }

    /** Рука игрока его скином: кожа и рукав второго слоя (если включён в настройках скина). */
    static void draw(AbstractClientPlayerEntity player, Sol sol, Vector3f outer, float unit, boolean right, float wscale,
                     float lm, MatrixStack matrices, VertexConsumerProvider vcp, int light, int overlay) {
        if (player.isInvisible() || !sol.valid) {
            return;
        }
        boolean slim = "slim".equals(player.getModel());
        Identifier skin = player.getSkinTexture();
        render(sol, outer, unit, right, slim, wscale, 0f, lm, false, matrices,
                vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(skin)), light, overlay);
        if (player.isPartVisible(right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE)) {
            render(sol, outer, unit, right, slim, wscale, 0.25f, lm, true, matrices,
                    vcp.getBuffer(RenderLayer.getEntityTranslucent(skin)), light, overlay);
        }
    }
}
