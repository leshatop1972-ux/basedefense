package com.lesha_top1972.basedefense.mixin.client;
import com.lesha_top1972.basedefense.client.weather.WeatherClient;
import com.lesha_top1972.basedefense.client.atmosphere.AmbientScene;
import com.lesha_top1972.basedefense.client.atmosphere.SpatialAcoustics;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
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
        float volume=cir.getReturnValue()*SpatialAcoustics.gain(sound);
        if(sound.getCategory()==SoundCategory.AMBIENT && WeatherClient.active()){
            volume*=1-.48f*WeatherClient.localPrecipitation()*WeatherClient.exposure();
            if(sound.getId().getNamespace().equals("minecraft"))volume*=1-.44f*AmbientScene.anomaly(1)*(1-.72f*AmbientScene.anomalyKind());
        }
        cir.setReturnValue(volume);
    }
    @Inject(method="play(Lnet/minecraft/client/sound/SoundInstance;)V",at=@At("TAIL"))
    private void basedefense$reflections(SoundInstance sound,CallbackInfo ci){SpatialAcoustics.played(sound);}
}
