package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.effect.ModEffects;
import com.lesha_top1972.basedefense.skill.SkillEffects;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Значки эффектов навыков над врагами (маленькие, лицом к камере, число — стаки, если их больше одного).
 * Рисуется из LivingEntityRendererMixin после самой сущности. Игроков и самого себя не трогаем.
 */
public final class EffectBillboard {

    /** Что показываем и в каком порядке. */
    private static final StatusEffect[] SHOWN = {
            ModEffects.TREMOR, SkillEffects.TREMOR_BURN, SkillEffects.DAZE, SkillEffects.VULNERABLE,
            SkillEffects.BINDING, SkillEffects.DAMAGE_DOWN, SkillEffects.OPPRESSION, SkillEffects.RUSH,
            SkillEffects.DAMAGE_UP};

    private static final float PIXEL = 0.02f;       // блоков в одном «пикселе» значка (значок 9×9 ≈ 0.18 блока)
    private static final int ICON = 9;
    private static final int STEP = 10;
    private static final int LIGHT = 0xF000F0;
    private static final double MAX_DIST = 24.0;

    private EffectBillboard() {
    }

    public static void render(LivingEntity e, MatrixStack matrices, VertexConsumerProvider vcp) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (e == mc.player || e instanceof PlayerEntity || e.isInvisible() || !e.isAlive()
                || e.getActiveStatusEffects().isEmpty()) {
            return;
        }
        if (mc.gameRenderer.getCamera().getPos().squaredDistanceTo(e.getPos()) > MAX_DIST * MAX_DIST) {
            return;
        }
        List<StatusEffect> list = new ArrayList<>();
        List<Integer> stacks = new ArrayList<>();
        for (StatusEffect fx : SHOWN) {
            StatusEffectInstance inst = e.getStatusEffect(fx);
            if (inst != null) {
                list.add(fx);
                stacks.add(inst.getAmplifier() + 1);
            }
        }
        if (list.isEmpty()) {
            return;
        }
        TextRenderer tr = mc.textRenderer;
        matrices.push();
        matrices.translate(0.0, e.getHeight() + 0.55, 0.0);
        matrices.multiply(mc.getEntityRenderDispatcher().getRotation());
        matrices.scale(-PIXEL, -PIXEL, PIXEL);
        int n = list.size();
        for (int i = 0; i < n; i++) {
            Identifier id = Registries.STATUS_EFFECT.getId(list.get(i));
            if (id == null) {
                continue;
            }
            Identifier tex = new Identifier(id.getNamespace(), "textures/mob_effect/" + id.getPath() + ".png");
            float x = (i - n / 2f) * STEP + (STEP - ICON) / 2f;
            float y = -ICON;
            Matrix4f pos = matrices.peek().getPositionMatrix();
            Matrix3f nor = matrices.peek().getNormalMatrix();
            VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(tex));
            vertex(vc, pos, nor, x, y, 0f, 0f);
            vertex(vc, pos, nor, x, y + ICON, 0f, 1f);
            vertex(vc, pos, nor, x + ICON, y + ICON, 1f, 1f);
            vertex(vc, pos, nor, x + ICON, y, 1f, 0f);
            int st = stacks.get(i);
            if (st > 1) {
                String t = Integer.toString(st);
                float k = 0.6f;
                matrices.push();
                matrices.translate(x + ICON + 0.5f - tr.getWidth(t) * k, y + ICON - 8f * k + 0.5f, 0f);
                matrices.scale(k, k, 1f);
                tr.draw(t, 0f, 0f, 0xFFFFFFFF, true, matrices.peek().getPositionMatrix(), vcp,
                        TextRenderer.TextLayerType.POLYGON_OFFSET, 0, LIGHT);
                matrices.pop();
            }
        }
        matrices.pop();
    }

    private static void vertex(VertexConsumer vc, Matrix4f pos, Matrix3f nor, float x, float y, float u, float v) {
        vc.vertex(pos, x, y, 0f).color(255, 255, 255, 255).texture(u, v).overlay(OverlayTexture.DEFAULT_UV)
                .light(LIGHT).normal(nor, 0f, 0f, 1f).next();
    }
}
