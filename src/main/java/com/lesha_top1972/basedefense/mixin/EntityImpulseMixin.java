package com.lesha_top1972.basedefense.mixin;

import com.lesha_top1972.basedefense.skill.StrengthTest;
import com.lesha_top1972.basedefense.skill.TestSequence;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
public abstract class EntityImpulseMixin {
    // Both addVelocity overloads and network velocity updates end here in Yarn 1.20.1.
    // The skill itself moves via checked move calls, independently of velocity.
    @ModifyVariable(method = "setVelocity(Lnet/minecraft/util/math/Vec3d;)V", at = @At("HEAD"), argsOnly = true)
    private Vec3d basedefense$braceCleaver(Vec3d velocity) {
        if ((Object)this instanceof PlayerEntity player && StrengthTest.braced(player)) {
            return TestSequence.grounded(velocity);
        }
        return velocity;
    }
}
