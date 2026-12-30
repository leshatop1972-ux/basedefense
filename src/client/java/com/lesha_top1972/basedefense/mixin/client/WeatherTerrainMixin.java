package com.lesha_top1972.basedefense.mixin.client;
import com.lesha_top1972.basedefense.client.weather.TerrainWeatherShader;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.gl.ShaderProgram;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(GameRenderer.class)
public abstract class WeatherTerrainMixin {
    @Inject(method="getRenderTypeSolidProgram",at=@At("RETURN"),cancellable=true)
    private static void basedefense$solid(CallbackInfoReturnable<ShaderProgram> cir) { cir.setReturnValue(TerrainWeatherShader.select(cir.getReturnValue(),0)); }
    @Inject(method="getRenderTypeCutoutProgram",at=@At("RETURN"),cancellable=true)
    private static void basedefense$cutout(CallbackInfoReturnable<ShaderProgram> cir) { cir.setReturnValue(TerrainWeatherShader.select(cir.getReturnValue(),.1f)); }
    @Inject(method="getRenderTypeCutoutMippedProgram",at=@At("RETURN"),cancellable=true)
    private static void basedefense$mipped(CallbackInfoReturnable<ShaderProgram> cir) { cir.setReturnValue(TerrainWeatherShader.select(cir.getReturnValue(),.5f)); }
    @Inject(method="getRenderTypeTranslucentProgram",at=@At("RETURN"),cancellable=true)
    private static void basedefense$water(CallbackInfoReturnable<ShaderProgram> cir) { cir.setReturnValue(TerrainWeatherShader.select(cir.getReturnValue(),-1)); }
}
