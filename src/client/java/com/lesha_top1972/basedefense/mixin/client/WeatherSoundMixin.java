package com.lesha_top1972.basedefense.mixin.client;
import com.lesha_top1972.basedefense.client.weather.WeatherClient;
import net.minecraft.client.sound.SoundSystem;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(SoundSystem.class)
public abstract class WeatherSoundMixin {
    @Inject(method="getAdjustedVolume(Lnet/minecraft/client/sound/SoundInstance;)F",at=@At("RETURN"),cancellable=true)
    private void basedefense$weatherDucking(SoundInstance sound,CallbackInfoReturnable<Float> cir) {
        if(sound.getCategory()==SoundCategory.AMBIENT && WeatherClient.active())
            cir.setReturnValue(cir.getReturnValue()*(1-.48f*WeatherClient.localPrecipitation()*WeatherClient.exposure()));
    }
}
