package com.lesha_top1972.basedefense.mixin.client;
import com.lesha_top1972.basedefense.client.weapon.SpearClient;

import com.lesha_top1972.basedefense.client.weapon.CleaverClient;
import com.lesha_top1972.basedefense.client.skill.CounterFx;
import com.lesha_top1972.basedefense.client.weapon.KatanaClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Камера от 1‑го лица с катаной: крен, наклон и поворот из клипа (за ударом камера чуть «ведёт»).
 * tiltViewWhenHurt вызывается и для мира, и для рук — поворачивается весь вид.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void basedefense$dashFov(net.minecraft.client.render.Camera camera, float delta, boolean changing,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Double> result) {
        if (!changing) return;
        if(camera.isThirdPerson() && camera.getFocusedEntity()!=null && com.lesha_top1972.basedefense.client.skill.SkillClient.cinematicAge(camera.getFocusedEntity().getId())>=0) return;
        float boost = CounterFx.fov() + SpearClient.fov();
        float[] shot=CleaverClient.strengthCamera();
        if (shot!=null) {
            float amount=net.minecraft.client.MinecraftClient.getInstance().options.getFovEffectScale().getValue().floatValue();
            boost+=shot[6]*amount*(camera.isThirdPerson()?.52f:1)
                    *Math.min(1,result.getReturnValue().floatValue()/60f);
        }
        if (boost != 0) result.setReturnValue(result.getReturnValue() + boost);
    }

    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"))
    private void basedefense$katanaCamera(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        CounterFx.bank(matrices);
        SpearClient.bank(matrices);
        com.lesha_top1972.basedefense.client.skill.SkillView.impact(matrices);
        KatanaClient.applyCamera(matrices, tickDelta);
        CleaverClient.applyCamera(matrices, tickDelta);
    }
}
