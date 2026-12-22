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
 * Позы навыков. «Блок» — руки скрещены перед лицом.
 * Числа 1‑го лица совпадают с tools/skill_block_preview.py, 3‑го лица — с tools/skill_block_tp_preview.py.
 */
public final class SkillPose {

    // --- 3‑е лицо (рад): pitch, yaw, roll рук; yaw внутрь — минус у правой, плюс у левой
    private static final float[] TP_R = {-1.10f, -1.25f, 0f};
    private static final float[] TP_L = {-1.40f, 1.25f, 0f};

    // --- 1‑е лицо (камера, блоки: x вправо, y вверх, вперёд −z)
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

    private SkillPose() {
    }

    /** 3‑е лицо: руки плавно переходят в позу (вызывается после ванильных поз и поз оружия). */
    public static void applyModel(BipedEntityModel<?> model, LivingEntity entity) {
        if (!(model instanceof PlayerEntityModel) || SkillClient.skillOf(entity.getId()) != Skill.BLOCK.ordinal()) {
            return;
        }
        float w = SkillClient.weight(entity.getId());
        if (w <= 0f) {
            return;
        }
        float push = 0.18f * SkillClient.pulse(entity.getId());
        model.rightArm.pitch = MathHelper.lerp(w, model.rightArm.pitch, TP_R[0] - push);
        model.rightArm.yaw = MathHelper.lerp(w, model.rightArm.yaw, TP_R[1]);
        model.rightArm.roll = MathHelper.lerp(w, model.rightArm.roll, TP_R[2]);
        model.leftArm.pitch = MathHelper.lerp(w, model.leftArm.pitch, TP_L[0] - push);
        model.leftArm.yaw = MathHelper.lerp(w, model.leftArm.yaw, TP_L[1]);
        model.leftArm.roll = MathHelper.lerp(w, model.leftArm.roll, TP_L[2]);
    }

    /**
     * 1‑е лицо (из HeldItemRendererMixin): пока идёт поза — обе руки рисуем сами, предметы в руках прячем.
     * Возвращает true, если ванильную отрисовку руки надо отменить.
     */
    public static boolean renderFirstPerson(AbstractClientPlayerEntity player, Hand hand, MatrixStack matrices,
                                            VertexConsumerProvider vcp, int light) {
        if (player != MinecraftClient.getInstance().player
                || SkillClient.skillOf(player.getId()) != Skill.BLOCK.ordinal()) {
            return false;
        }
        float w = SkillClient.weight(player.getId());
        if (w <= 0.001f) {
            return false;
        }
        if (hand != Hand.MAIN_HAND) {
            return true;                                   // обе руки рисуются одним вызовом
        }
        float push = PUSH * SkillClient.pulse(player.getId());
        Vector3f handR = lerp(REST_R, GUARD_R, w).sub(0f, 0f, push);
        Vector3f handL = lerp(REST_L, GUARD_L, w).sub(0f, 0f, push);
        FpArms.render(player, matrices, vcp, light, handR, BLADE, ANCHOR_R, handL, BLADE, ANCHOR_L, SCALE, WIDTH);
        return true;
    }

    private static Vector3f lerp(Vector3f a, Vector3f b, float t) {
        return new Vector3f(a).lerp(b, t);
    }
}
