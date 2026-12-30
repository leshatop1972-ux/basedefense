package com.lesha_top1972.basedefense.mixin.client;
import com.lesha_top1972.basedefense.client.weather.WeatherClient;
import net.minecraft.entity.LightningEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LightningEntity.class)
public abstract class WeatherLightningMixin {
    @Redirect(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/World;playSound(DDDLnet/minecraft/sound/SoundEvent;Lnet/minecraft/sound/SoundCategory;FFZ)V",ordinal=0))
    private void basedefense$thunder(World world,double x,double y,double z,SoundEvent event,SoundCategory category,float volume,float pitch,boolean delay) {
        if (WeatherClient.active()) WeatherClient.realThunder(x,y,z);
        else world.playSound(x,y,z,event,category,volume,pitch,delay);
    }
}
