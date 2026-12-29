package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.skill.Skill;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;

import java.util.Locale;

/**
 * Справа от хотбара: «Сила духа» — просто цветное число (справа от полоски еды) и три ячейки навыков
 * с буквой клавиши и шторкой перезарядки.
 */
final class SpiritHud {

    private SpiritHud() {
    }

    static void init() {
        HudRenderCallback.EVENT.register(SpiritHud::render);
    }

    private static int lerpColor(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    /** Цвет числа: 0…50 бледный → золотой, 50…100 золотой → оранжевый; ниже 0 лиловый → красный. */
    static int color(int v) {
        if (v >= 50) {
            return lerpColor(0xE8C23A, 0xFF7A2A, (v - 50) / 50f);
        }
        if (v >= 0) {
            return lerpColor(0xC8C8C8, 0xE8D890, v / 50f);
        }
        return lerpColor(0xB9A4E0, 0xE0384A, -v / 100f);
    }

    private static void render(DrawContext ctx, float tickDelta) {
        MinecraftClient c = MinecraftClient.getInstance();
        ClientPlayerEntity p = c.player;
        if (p == null || c.options.hudHidden || p.isSpectator()) {
            return;
        }
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        // вторая рука игрока-левши стоит справа от хотбара — сдвигаемся
        int x0 = w / 2 + 95 + (c.options.getMainArm().getValue() == Arm.LEFT ? 30 : 0);
        // Сила духа — просто цифра справа от полоски еды
        int v = SkillClient.spirit;
        ctx.drawText(c.textRenderer, Integer.toString(v), x0 + 1, h - 38, color(v), true);
        if (SkillClient.memories>0) {
            ctx.drawTexture(new Identifier(Basedefense.MOD_ID,"textures/mob_effect/forgotten_memories.png"),
                    x0+24,h-40,0,0,12,12,12,12);
            ctx.drawText(c.textRenderer,Integer.toString(SkillClient.memories),x0+38,h-38,0xff8edfff,true);
        }
        // ячейки навыков
        for (int i = 0; i < com.lesha_top1972.basedefense.skill.SpiritState.ACTIVE; i++) {
            int x = x0 + i * 20;
            int y = h - 21;
            ctx.fill(x, y, x + 18, y + 18, 0xC0100C18);
            Skill sk = Skill.byId(SkillClient.SLOTS[i]);
            frame(ctx, x, y, 18, 18, sk == null ? 0xFF38344A : 0xFF000000 | sk.color);
            if (sk != null) {
                ctx.drawTexture(new Identifier(Basedefense.MOD_ID, "textures/gui/skill/" + sk.id + ".png"),
                        x + 1, y + 1, 0, 0, 16, 16, 16, 16);
                float left = SkillClient.cooldownFraction(sk);
                if (left > 0f) {
                    int top = y + 1 + Math.round(16 * (1f - left));
                    ctx.fill(x + 1, top, x + 17, y + 17, 0xA0101018);
                }
                if (SkillClient.casting(p.getId()) && SkillClient.skillOf(p.getId()) == sk.ordinal()) {
                    frame(ctx, x + 1, y + 1, 16, 16, 0xFFFFFFFF);
                }
            }
            String key = SkillClient.key(i).getBoundKeyLocalizedText().getString().toUpperCase(Locale.ROOT);
            if (key.length() > 2) {
                key = key.substring(0, 2);
            }
            ctx.drawText(c.textRenderer, key, x + 17 - c.textRenderer.getWidth(key), y + 9, 0xFFE0E0E0, true);
        }
    }

    private static void frame(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x, y, x + w, y + 1, color);
        ctx.fill(x, y + h - 1, x + w, y + h, color);
        ctx.fill(x, y, x + 1, y + h, color);
        ctx.fill(x + w - 1, y, x + w, y + h, color);
    }
}
