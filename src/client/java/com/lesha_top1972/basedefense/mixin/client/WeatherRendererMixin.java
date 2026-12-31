package com.lesha_top1972.basedefense.mixin.client;
import com.lesha_top1972.basedefense.client.weather.WeatherClient;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.world.biome.Biome;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public abstract class WeatherRendererMixin {
    @Redirect(method="renderWeather",at=@At(value="INVOKE", target="Lnet/minecraft/world/biome/Biome;getPrecipitation(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/world/biome/Biome$Precipitation;"))
    private Biome.Precipitation basedefense$rain(Biome b, BlockPos pos) {
        Biome.Precipitation type=b.getPrecipitation(pos);
        return WeatherClient.active() && type!=Biome.Precipitation.NONE ? Biome.Precipitation.NONE : type;
    }
    @Inject(method="tickRainSplashing",at=@At("HEAD"),cancellable=true)
    private void basedefense$rainSound(Camera c, CallbackInfo ci) {
        if(WeatherClient.active()) ci.cancel();
    }
}
