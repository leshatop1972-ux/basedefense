package com.lesha_top1972.basedefense.mixin.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.AbstractInventoryScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.screen.recipebook.RecipeBookWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin extends AbstractInventoryScreen<PlayerScreenHandler> {

    @Shadow
    @Final
    private RecipeBookWidget recipeBook;

    private InventoryScreenMixin(PlayerScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
    }

    @org.spongepowered.asm.mixin.Unique
    private net.minecraft.client.gui.widget.ButtonWidget basedefense$skills;

    @Inject(method = "init", at = @At("TAIL"))
    private void basedefense$addSkills(CallbackInfo ci) {
        basedefense$skills = addDrawableChild(
                net.minecraft.client.gui.widget.ButtonWidget.builder(Text.empty(), button -> {
                    if (handler.getCursorStack().isEmpty())
                        client.setScreen(new com.lesha_top1972.basedefense.client.skill.CombatScreen(this));
                }).dimensions(x + 128, y + 61, 20, 18)
                  .tooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.literal("Боевое меню"))).build());
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void basedefense$moveSkills(DrawContext ctx, int mx, int my, float delta, CallbackInfo ci) {
        basedefense$skills.setX(x + 128);
        basedefense$skills.visible = !recipeBook.isOpen() || width >= 379;
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void basedefense$skillIcon(DrawContext ctx, int mx, int my, float delta, CallbackInfo ci) {
        if (basedefense$skills.visible)
            ctx.drawTexture(new net.minecraft.util.Identifier("basedefense","textures/gui/skill/menu.png"),
                    x + 131, y + 63, 0, 0, 14, 14, 14, 14);
    }
}
