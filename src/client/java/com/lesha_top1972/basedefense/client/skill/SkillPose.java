package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.client.weapon.fp.FpArms;
import com.lesha_top1972.basedefense.skill.Skill;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector3f;

/**
 * Позы навыков. «Блок» — руки скрещены перед лицом; «Блок‑Тремор» — кулаки у лица, контратака правой рукой.
 * Числа «Блока» — в tools/skill_block_preview.py и tools/skill_block_tp_preview.py, «Блок‑Тремора» — в tools/skill_bt_preview.py.
 */
public final class SkillPose {

    // ===================================================================== Блок
    // 3‑е лицо (рад): pitch, yaw, roll рук; yaw внутрь — минус у правой, плюс у левой
    private static final float[] TP_R = {-1.10f, -1.25f, 0f};
    private static final float[] TP_L = {-1.40f, 1.25f, 0f};

    // 1‑е лицо (камера, блоки: x вправо, y вверх, вперёд −z)
    private static final float SCALE = 1.0f;
    private static final float WIDTH = 0.62f;
    private static final Vector3f ANCHOR_R = new Vector3f(0.38f, -0.46f, 0.10f);
    private static final Vector3f ANCHOR_L = new Vector3f(-0.38f, -0.46f, 0.10f);
    private static final Vector3f REST_R = new Vector3f(0.42f, -0.50f, -0.46f);
    private static final Vector3f REST_L = new Vector3f(-0.42f, -0.50f, -0.46f);
    private static final Vector3f GUARD_R = new Vector3f(-0.10f, -0.04f, -0.50f);
    private static final Vector3f GUARD_L = new Vector3f(0.12f, -0.13f, -0.47f);
    private static final Vector3f BLADE = new Vector3f(0.0f, 0.7f, -0.7f);
    /** На сколько руки уходят вперёд, когда стойка приняла удар. */
    private static final float PUSH = 0.07f;

    // ===================================================================== Блок‑Тремор
    private static final float[] BT_TP_GUARD_R = {-2.05f, -0.30f, 0f};
    private static final float[] BT_TP_GUARD_L = {-2.05f, 0.30f, 0f};
    private static final float[] BT_TP_WIND_R = {-1.25f, -0.55f, 0.15f};
    private static final float[] BT_TP_STRIKE_R = {-1.57f, 0.12f, 0f};

    private static final Vector3f BT_GUARD_R = new Vector3f(0.15f, -0.10f, -0.52f);
    private static final Vector3f BT_GUARD_L = new Vector3f(-0.15f, -0.10f, -0.52f);
    private static final Vector3f BT_WIND_R = new Vector3f(0.34f, -0.26f, -0.26f);
    private static final Vector3f BT_STRIKE_R = new Vector3f(0.05f, -0.12f, -0.95f);
    private static final Vector3f BT_BLADE_R = new Vector3f(-0.6f, 0.8f, 0.0f);
    private static final Vector3f BT_BLADE_L = new Vector3f(0.6f, 0.8f, 0.0f);

    private SkillPose() {
    }

    private static float smooth(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }

    /**
     * Контратака по времени t (тики с её начала): {замах 0..1, удар 0..1}.
     * 0–2 реакция, 2–8 замах, 8–10.5 удар, держим до 16, 16–30 возвращение в стойку.
     */
    private static float[] counter(float t) {
        if (t < 2f) {
            return new float[]{0f, 0f};
        }
        if (t < 8f) {
            return new float[]{smooth((t - 2f) / 6f), 0f};
        }
        float s = smooth((t - 8f) / 2.5f);
        float e = t < 16f ? s : 1f - smooth((t - 16f) / 14f);
        return new float[]{1f - s, e};
    }

    /** 3‑е лицо: руки плавно переходят в позу (вызывается после ванильных поз и поз оружия). */
    public static void applyModel(BipedEntityModel<?> model, LivingEntity entity) {
        if (!(model instanceof PlayerEntityModel)) {
            return;
        }
        int skill = SkillClient.skillOf(entity.getId());
        if (skill < 0) {
            return;
        }
        float w = SkillClient.weight(entity.getId());
        if (w <= 0f) {
            return;
        }
        if (skill == Skill.BLOCK.ordinal()) {
            float push = 0.18f * SkillClient.pulse(entity.getId());
            setArm(model.rightArm, w, TP_R[0] - push, TP_R[1], TP_R[2]);
            setArm(model.leftArm, w, TP_L[0] - push, TP_L[1], TP_L[2]);
        } else if (skill == Skill.BLOCK_TREMOR.ordinal()) {
            float[] c = counter(SkillClient.counterTime(entity.getId()));
            float u = c[0];
            float e = c[1];
            float[] r = new float[3];
            for (int i = 0; i < 3; i++) {
                r[i] = BT_TP_GUARD_R[i] + (BT_TP_WIND_R[i] - BT_TP_GUARD_R[i]) * u
                        + (BT_TP_STRIKE_R[i] - BT_TP_GUARD_R[i]) * e;
            }
            setArm(model.rightArm, w, r[0], r[1], r[2]);
            setArm(model.leftArm, w, BT_TP_GUARD_L[0], BT_TP_GUARD_L[1], BT_TP_GUARD_L[2]);
        }
    }

    private static void setArm(net.minecraft.client.model.ModelPart arm, float w, float pitch, float yaw, float roll) {
        arm.pitch = MathHelper.lerp(w, arm.pitch, pitch);
        arm.yaw = MathHelper.lerp(w, arm.yaw, yaw);
        arm.roll = MathHelper.lerp(w, arm.roll, roll);
    }

    /**
     * 1‑е лицо (из HeldItemRendererMixin): пока идёт поза — обе руки рисуем сами, предметы в руках прячем.
     * Возвращает true, если ванильную отрисовку руки надо отменить.
     */
    public static boolean renderFirstPerson(AbstractClientPlayerEntity player, Hand hand, MatrixStack matrices,
                                            VertexConsumerProvider vcp, int light) {
        if (player != MinecraftClient.getInstance().player) {
            return false;
        }
        int skill = SkillClient.skillOf(player.getId());
        if (skill != Skill.BLOCK.ordinal() && skill != Skill.BLOCK_TREMOR.ordinal()) {
            return false;
        }
        float w = SkillClient.weight(player.getId());
        if (w <= 0.001f) {
            return false;
        }
        if (hand != Hand.MAIN_HAND) {
            return true;                                   // обе руки рисуются одним вызовом
        }
        if (skill == Skill.BLOCK.ordinal()) {
            float push = PUSH * SkillClient.pulse(player.getId());
            Vector3f handR = lerp(REST_R, GUARD_R, w).sub(0f, 0f, push);
            Vector3f handL = lerp(REST_L, GUARD_L, w).sub(0f, 0f, push);
            FpArms.render(player, matrices, vcp, light, handR, BLADE, ANCHOR_R, handL, BLADE, ANCHOR_L, SCALE, WIDTH);
        } else {
            float[] c = counter(SkillClient.counterTime(player.getId()));
            Vector3f guardR = lerp(REST_R, BT_GUARD_R, w);
            Vector3f handR = new Vector3f(guardR)
                    .add(new Vector3f(BT_WIND_R).sub(guardR).mul(c[0]))
                    .add(new Vector3f(BT_STRIKE_R).sub(guardR).mul(c[1]));
            Vector3f handL = lerp(REST_L, BT_GUARD_L, w);
            FpArms.render(player, matrices, vcp, light, handR, BT_BLADE_R, ANCHOR_R, handL, BT_BLADE_L, ANCHOR_L, SCALE, WIDTH);
        }
        return true;
    }

    private static Vector3f lerp(Vector3f a, Vector3f b, float t) {
        return new Vector3f(a).lerp(b, t);
    }
}
