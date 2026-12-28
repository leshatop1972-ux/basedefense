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

    private static final int[][] CR = {{1, 1}, {1, -1}, {-1, -1}, {-1, 1}};

    /** Решение руки: плечо, локоть, конец кулака. */
    static final class Sol {
        final Vector3f s = new Vector3f();
        final Vector3f e = new Vector3f();
        final Vector3f t = new Vector3f();
        final Vector3f side = new Vector3f();
        final Vector3f foreSide = new Vector3f();
        final Vector3f middleSide = new Vector3f();
        final Vector3f middleAxis = new Vector3f();
        boolean valid;
        float wrist;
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

    // A bent arm cannot fold through its own thickness. Limit flexion to 145°
    // and distribute axial rotation across the elbow bevel.
    static final float MAX_FLEX = (float)Math.toRadians(145);
    static final float MAX_ROLL = (float)Math.toRadians(48);

    /** Carry a bind frame along the aim, then around the elbow hinge.
     * No previous-frame state: seeking, different FPS and extra render passes agree. */
    static Sol solve(Vector3f shoulder, Vector3f tip, Vector3f pole, Vector3f forward,
                     Vector3f outer, float unit, float lm, Sol out) {
        out.valid = false;
        float a = UP*lm*unit, b = FORE*lm*unit;
        if (!shoulder.isFinite() || !tip.isFinite() || !pole.isFinite() ||
                !Float.isFinite(out.wrist) || !(a>0) || !(b>0)) return out;
        Vector3f axis = new Vector3f(tip).sub(shoulder);
        float distance = axis.length();
        if (distance < 1e-6f) axis.set(forward);
        else axis.div(distance);
        float floor = (float)Math.sqrt(a*a+b*b+2*a*b*Math.cos(MAX_FLEX));
        float reach = Math.max(floor,Math.min(distance,(a+b)*.999f));
        float cosine = Math.max(-1f,Math.min(1f,(a*a+reach*reach-b*b)/(2*a*reach)));
        float sine = (float)Math.sqrt(Math.max(0,1-cosine*cosine));

        Quaternionf aim = new Quaternionf().rotationTo(forward,axis);
        Vector3f side = aim.transform(new Vector3f(outer));
        // A pure projection flips sign if the aim passes through the pole.
        // Transport the reference first, then let the projected pole steer it.
        Vector3f bend = aim.transform(perp(pole,forward,outer));
        if (pole.lengthSquared()>1e-8f) {
            Vector3f steer = new Vector3f(pole).normalize();
            steer.fma(-steer.dot(axis),axis);
            bend.fma(.72f,steer).normalize();
        }
        Vector3f upper = new Vector3f(axis).mul(cosine).fma(sine,bend).normalize();
        out.s.set(shoulder);
        out.e.set(shoulder).fma(a,upper);
        out.t.set(shoulder).fma(reach,axis);
        Vector3f lower = new Vector3f(out.t).sub(out.e).normalize();
        out.middleAxis.set(upper).add(lower).normalize();
        float roll = Math.max(-MAX_ROLL,Math.min(MAX_ROLL,out.wrist));
        transport(axis,upper,side,0,out.side);
        transport(axis,out.middleAxis,side,roll*.5f,out.middleSide);
        transport(axis,lower,side,roll,out.foreSide);
        out.valid = out.side.isFinite() && out.foreSide.isFinite() && out.middleSide.isFinite();
        return out;
    }

    private static void transport(Vector3f from, Vector3f to, Vector3f side, float roll, Vector3f result) {
        new Quaternionf().rotationTo(from,to).transform(side,result);
        result.rotateAxis(roll,to.x,to.y,to.z);
        result.fma(-result.dot(to),to).normalize();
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
     * @param wscale толщина (доля от обычной), infl — прибавка px (рукав второго слоя)
     */
    static void render(Sol sol, float unit, boolean right, boolean slim, float wscale, float infl, float lm,
                       boolean sleeve, MatrixStack matrices, VertexConsumer vc, int light, int overlay) {
        if (!sol.valid) {
            return;
        }
        Vector3f u1 = new Vector3f(sol.e).sub(sol.s).normalize();
        Vector3f fv = new Vector3f(sol.t).sub(sol.e);
        Vector3f u2 = new Vector3f(fv).normalize();
        Vector3f s1 = sol.side, s2 = sol.foreSide;
        float hw = ((slim ? 1.5f : 2f) * wscale + infl) * unit;
        float hd = (2f * wscale + infl) * unit;
        // Two rigid sections. Sweep only the elbow around its hinge, never shear the fist.
        Vector3f[][] rings = {
                flat(new Vector3f(sol.s).fma(-CAP * lm * unit, u1), u1, s1, hw, hd),
                flat(sol.e, u1, s1, hw, hd),
                flat(sol.e, sol.middleAxis, sol.middleSide, hw, hd),
                flat(sol.e, u2, s2, hw, hd),
                flat(sol.t, u2, s2, hw, hd)
        };
        float[] rows = {0f, 5.75f, 6f, 6.25f, 12f};
        int[][] segs = {{0, 1}, {1, 2}, {2, 3}, {3, 4}};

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
        mesh(rings, rows, segs, w, bx, by, right, u1, u2, matrices, vc, light, overlay);
    }

    /** Two rigid five-pixel segments, a rolling knee bevel and a separate two-pixel
     * shoe. Transport each side vector around the hinge to avoid a UV flip at full reach. */
    static void articulatedLeg(AbstractClientPlayerEntity player,boolean right,SkillRig.LegPose pose,
                               MatrixStack matrices,VertexConsumerProvider vcp,int light,int overlay){
        var hip=pose.hip();
        var ankle=pose.ankle();
        var axis=new Vector3f(ankle).sub(hip);
        float bend=(float)Math.sqrt(Math.max(0,25-axis.lengthSquared()*.25f));
        axis.normalize();
        float sign=right?-1:1;
        var pole=perp(new Vector3f(.21f*sign,0,-1),axis,new Vector3f(sign,0,0));
        var knee=new Vector3f(hip).lerp(ankle,.5f).fma(bend,pole);
        var thigh=new Vector3f(knee).sub(hip).normalize();
        var shin=new Vector3f(ankle).sub(knee).normalize();
        var side=new Vector3f(pose.side()).mul(sign);
        var middle=perp(new Vector3f(side).lerp(new Vector3f(sign,0,0),.32f*pose.weight()),axis,side);
        var above=new Quaternionf().rotationTo(axis,thigh).transform(new Vector3f(middle));
        var below=new Quaternionf().rotationTo(axis,shin).transform(new Vector3f(middle));
        boolean pants=player.isPartVisible(right?PlayerModelPart.RIGHT_PANTS_LEG:PlayerModelPart.LEFT_PANTS_LEG);
        for(int layer=0;layer<=(pants?1:0);layer++){
            float w=2+layer*.25f;
            Vector3f[][] rings={
                flat(hip,thigh,above,w,w),
                flat(knee,thigh,above,w,w),
                flat(knee,axis,middle,w,w),
                flat(knee,shin,below,w,w),
                flat(ankle,shin,below,w,w),
                flat(ankle,pose.down(),side,w,w),
                flat(new Vector3f(ankle).fma(2,pose.down()),pose.down(),side,w,w)
            };
            int bx=right?0:layer==0?16:0;
            int by=right?16+16*layer:48;
            var material=layer==0?RenderLayer.getEntityCutoutNoCull(player.getSkinTexture()):
                    RenderLayer.getEntityTranslucent(player.getSkinTexture());
            mesh(rings,new float[]{0,4.72f,5,5.28f,9.85f,10,12},
                    new int[][]{{0,1},{1,2},{2,3},{3,4},{4,5},{5,6}},4,bx,by,right,thigh,pose.down(),
                    matrices,vcp.getBuffer(material),light,overlay);
        }
    }

    /** Continuous skin strip from hip to ankle. Bend toward the toes, pin the sole. */
    static void leg(AbstractClientPlayerEntity player, boolean right, float hipY, float hipZ,
                    float footZ, float lift, float spread, MatrixStack matrices, VertexConsumerProvider vcp,
                    int light, int overlay) {
        float side = right ? -1 : 1;
        Vector3f hip = new Vector3f(side*1.9f, hipY, hipZ);
        Vector3f ankle = new Vector3f(side*(1.9f+spread), 22-lift, footZ);
        Vector3f axis = new Vector3f(ankle).sub(hip);
        float bend = (float)Math.sqrt(Math.max(0,25-axis.lengthSquared()*.25f));
        Vector3f pole = perp(new Vector3f(.18f*side,0,-1),axis.normalize(),new Vector3f(0,0,-1));
        Vector3f knee = new Vector3f(hip).lerp(ankle,.5f).add(pole.mul(bend));
        Vector3f down = new Vector3f(0,1,0);
        Vector3f outer = new Vector3f(side,0,0);
        boolean pants = player.isPartVisible(right ? PlayerModelPart.RIGHT_PANTS_LEG : PlayerModelPart.LEFT_PANTS_LEG);
        for (int layer=0; layer<=(pants?1:0); layer++) {
            float width = 2 + layer*.25f;
            Vector3f[][] rings = {
                flat(hip,down,outer,width,width),
                flat(knee,axis,perp(outer,axis,outer),width,width),
                flat(ankle,down,outer,width,width),
                flat(new Vector3f(ankle).add(0,2,0),down,outer,width,width)
            };
            int bx = right ? 0 : layer==0 ? 16 : 0;
            int by = right ? 16+16*layer : 48;
            mesh(rings,new float[]{0,5,10,12},new int[][]{{0,1},{1,2},{2,3}},4,bx,by,right,down,down,
                    matrices,vcp.getBuffer(layer==0 ? RenderLayer.getEntityCutoutNoCull(player.getSkinTexture())
                    : RenderLayer.getEntityTranslucent(player.getSkinTexture())),light,overlay);
        }
    }

    /** Shoulder line follows the chest, belt follows the pelvis. UV rows are
     * continuous along the waist so the jacket cannot split at the seam. */
    static void torso(AbstractClientPlayerEntity player, SkillRig.St pose, MatrixStack matrices,
                      VertexConsumerProvider vcp, int light, int overlay) {
        Vector3f hip = new Vector3f(0, pose.hipY, pose.hipZ);
        Vector3f axis = new Vector3f(hip).sub(pose.neck).normalize();
        Vector3f down = new Vector3f(0,1,0);
        Vector3f belt = new Vector3f(-1,0,0).rotateY(pose.pelvis);
        Vector3f waist = new Vector3f(pose.neck).lerp(hip,.64f);
        Vector3f mid = perp(new Vector3f(pose.outR).lerp(belt,.45f),axis,belt);
        for (int layer=0; layer<=(player.isPartVisible(PlayerModelPart.JACKET)?1:0); layer++) {
            float w = 4+.25f*layer, d = 2+.25f*layer;
            Vector3f[][] rings = {
                flat(pose.neck,axis,pose.outR,w,d),
                flat(new Vector3f(pose.neck).lerp(hip,.38f),axis,pose.outR,w,d),
                flat(waist,axis,mid,w,d),
                flat(hip,down,belt,w,d)
            };
            mesh(rings,new float[]{0,4.56f,7.68f,12},new int[][]{{0,1},{1,2},{2,3}},8,16,
                    16+layer*16,true,axis,down,matrices,vcp.getBuffer(layer==0
                    ? RenderLayer.getEntityCutoutNoCull(player.getSkinTexture())
                    : RenderLayer.getEntityTranslucent(player.getSkinTexture())),light,overlay);
        }
    }

    private static void mesh(Vector3f[][] rings, float[] rows, int[][] segs, int w, int bx, int by,
                             boolean right, Vector3f u1, Vector3f u2, MatrixStack matrices,
                             VertexConsumer vc, int light, int overlay) {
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
        Vector3f[] b = rings[rings.length-1];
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
    static void draw(AbstractClientPlayerEntity player, Sol sol, float unit, boolean right, float wscale,
                     float lm, MatrixStack matrices, VertexConsumerProvider vcp, int light, int overlay) {
        if (player.isInvisible() || !sol.valid) {
            return;
        }
        boolean slim = "slim".equals(player.getModel());
        Identifier skin = player.getSkinTexture();
        render(sol, unit, right, slim, wscale, 0f, lm, false, matrices,
                vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(skin)), light, overlay);
        if (player.isPartVisible(right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE)) {
            render(sol, unit, right, slim, wscale, 0.25f, lm, true, matrices,
                    vcp.getBuffer(RenderLayer.getEntityTranslucent(skin)), light, overlay);
        }
    }
}
