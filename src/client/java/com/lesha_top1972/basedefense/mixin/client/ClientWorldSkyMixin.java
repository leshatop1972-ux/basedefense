package com.lesha_top1972.basedefense.mixin.client;

import com.lesha_top1972.basedefense.client.fog.FogVisuals;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientWorld.class)
public abstract class ClientWorldSkyMixin {

    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void basedefense$sky(Vec3d cameraPos, float tickDelta, CallbackInfoReturnable<Vec3d> cir) {
        cir.setReturnValue(FogVisuals.fog(tickDelta)>0 ? FogVisuals.tint(cir.getReturnValue(),tickDelta) : com.lesha_top1972.basedefense.client.weather.WeatherClient.tint(cir.getReturnValue(),tickDelta));
    }

    @Inject(method = "getCloudsColor", at = @At("RETURN"), cancellable = true)
    private void basedefense$clouds(float tickDelta, CallbackInfoReturnable<Vec3d> cir) {
        cir.setReturnValue(FogVisuals.fog(tickDelta)>0 ? FogVisuals.tint(cir.getReturnValue(),tickDelta) : com.lesha_top1972.basedefense.client.weather.WeatherClient.tint(cir.getReturnValue(),tickDelta));
    }
}
