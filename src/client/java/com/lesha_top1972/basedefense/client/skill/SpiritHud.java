package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.skill.Skill;
import com.lesha_top1972.basedefense.skill.Spirit;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;

import java.util.Locale;

/**
 * Справа от хотбара: окошко «Сила духа» (значок, число и полоска от центра) и четыре ячейки навыков
 * с буквой клавиши и шторкой перезарядки.
 */
final class SpiritHud {

    private static final Identifier ICON = new Identifier(Basedefense.MOD_ID, "textures/gui/spirit.png");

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
        int boxW = 4 * 20 - 2;
        int y0 = h - 45;
        // окошко СД
        int v = SkillClient.spirit;
        int col = color(v);
        ctx.fill(x0, y0, x0 + boxW, y0 + 22, 0xC0100C18);
        frame(ctx, x0, y0, boxW, 22, 0xFF4A4458);
        ctx.drawTexture(ICON, x0 + 2, y0 + 1, 0, 0, 16, 16, 16, 16);
        String s = Integer.toString(v);
        ctx.drawText(c.textRenderer, s, x0 + boxW - 3 - c.textRenderer.getWidth(s), y0 + 5, col, true);
        // полоска от центра: вправо — плюс (золото), влево — минус (лиловый → красный)
        int mid = x0 + boxW / 2;
        int half = boxW / 2 - 2;
        ctx.fill(x0 + 2, y0 + 18, x0 + boxW - 2, y0 + 20, 0xFF2A2634);
        int len = Math.round(half * Math.abs(v) / (float) Spirit.MAX);
        if (len > 0) {
            if (v > 0) {
                ctx.fill(mid, y0 + 18, mid + len, y0 + 20, col);
            } else {
                ctx.fill(mid - len, y0 + 18, mid, y0 + 20, col);
            }
        }
        ctx.fill(mid, y0 + 17, mid + 1, y0 + 21, 0xFF9A94A8);
        // ячейки навыков
        for (int i = 0; i < 4; i++) {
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
