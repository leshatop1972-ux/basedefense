package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.skill.SkillEffects;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/**
 * Экран при эффектах навыков: «Сдавливание» — слабая лиловая дымка по краям,
 * «Оглушение» — сильное затемнение и «плывущая» двойная дымка (размытие).
 */
final class SkillOverlay {

    private static final Identifier VIGNETTE = new Identifier(Basedefense.MOD_ID, "textures/misc/stun_vignette.png");

    private SkillOverlay() {
    }

    static void init() {
        HudRenderCallback.EVENT.register(SkillOverlay::render);
    }

    private static void shade(DrawContext ctx,int w,int h,CombatShade fx){
        if((fx.rim()>>>24)>0){
            ctx.fillGradient(0,0,w,h/fx.divisor(),fx.rim(),fx.inner());
            ctx.fillGradient(0,h*(fx.divisor()-1)/fx.divisor(),w,h,fx.inner(),fx.rim());
        }
        if((fx.tint()>>>24)>0)ctx.fill(0,0,w,h,fx.tint());
    }

    private static void render(DrawContext ctx, float tickDelta) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || c.options.hudHidden) {
            return;
        }
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        float time = c.player.age + tickDelta;
        float storm=SkillClient.stormAge(c.player.getId());
        if(storm>=0 && c.currentScreen==null && c.getCameraEntity()==c.player)
            shade(ctx,w,h,CombatShade.storm(storm,Math.min(1,MotionStudio.cameraStrength())));
        float slice=SkillClient.sliceAge(c.player.getId());
        if(slice>=0 && c.currentScreen==null && c.getCameraEntity()==c.player){
            shade(ctx,w,h,SkillClient.rift(c.player.getId())?CombatShade.rift(slice,Math.min(1,MotionStudio.cameraStrength())):CombatShade.severance(slice,Math.min(1,MotionStudio.cameraStrength())));
        }
        float ring=SkillClient.ringAge(c.player.getId());
        if(ring>=0 && c.currentScreen==null && c.getCameraEntity()==c.player)shade(ctx,w,h,CombatShade.ring(ring));
        float age=SkillClient.testAge(c.player.getId());
        if(age>=0 && c.currentScreen==null)shade(ctx,w,h,CombatShade.strength(age));
        StatusEffectInstance daze = c.player.getStatusEffect(SkillEffects.DAZE);
        if (daze != null) {
            float fade = MathHelper.clamp((daze.getDuration() - tickDelta) / 10f, 0f, 1f);
            ctx.fill(0, 0, w, h, ((int) (150 * fade) << 24) | 0x0A0A10);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            // две накладки, плывущие в разные стороны, — изображение «двоится» и расплывается
            for (int i = 0; i < 2; i++) {
                int sway = (int) (MathHelper.sin(time * (0.19f + 0.07f * i) + i * 2f) * (7 + 4 * i));
                RenderSystem.setShaderColor(1f, 1f, 1f, fade * 0.85f);
                ctx.drawTexture(VIGNETTE, sway - 8, -4 + i * 3, -90, 0f, 0f, w + 16, h + 8, w + 16, h + 8);
            }
            ctx.fill(0, 0, w, h, ((int) (28 * fade * (0.5f + 0.5f * MathHelper.sin(time * 0.3f))) << 24) | 0xFFFFFF);
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            RenderSystem.disableBlend();
            return;
        }
        StatusEffectInstance opp = c.player.getStatusEffect(SkillEffects.OPPRESSION);
        if (opp != null) {
            float fade = MathHelper.clamp((opp.getDuration() - tickDelta) / 20f, 0f, 1f);
            float k = Math.min(1f, 0.5f + 0.25f * opp.getAmplifier());
            ctx.fill(0, 0, w, h, ((int) (22 * fade * k) << 24) | 0x2A1838);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(0.8f, 0.7f, 1f, fade * 0.35f * k);
            ctx.drawTexture(VIGNETTE, 0, 0, -90, 0f, 0f, w, h, w, h);
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            RenderSystem.disableBlend();
        }
    }
}
