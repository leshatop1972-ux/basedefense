package com.lesha_top1972.basedefense.mixin;

import com.lesha_top1972.basedefense.effect.ModEffects;
import com.lesha_top1972.basedefense.skill.StrengthTest;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Заморозка: прыжок без силы (нельзя подпрыгнуть). */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    // Pause AI, navigation and travel, but keep baseTick, status effects, damage and death running.
    @Inject(method = "tickMovement", at = @At("HEAD"), cancellable = true)
    private void basedefense$holdTarget(CallbackInfo ci) {
        if (StrengthTest.held((LivingEntity)(Object)this)) ci.cancel();
    }

    // Endermen can teleport in response to damage outside the normal AI tick.
    @Inject(method = "teleport(DDDZ)Z", at = @At("HEAD"), cancellable = true)
    private void basedefense$holdTeleport(double x, double y, double z, boolean effects, CallbackInfoReturnable<Boolean> cir) {
        if (StrengthTest.held((LivingEntity)(Object)this)) cir.setReturnValue(false);
    }

    @Inject(method = "getJumpVelocity", at = @At("RETURN"), cancellable = true)
    private void basedefense$frozenJump(CallbackInfoReturnable<Float> cir) {
        if (ModEffects.isFrozen((LivingEntity) (Object) this)) {
            cir.setReturnValue(0.0f);
        }
    }
}
