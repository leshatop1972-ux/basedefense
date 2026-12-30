package com.lesha_top1972.basedefense.mixin.client;
import com.lesha_top1972.basedefense.client.weather.WeatherClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.texture.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(LightmapTextureManager.class)
public abstract class WeatherLightmapMixin {
    @Inject(method="update",at=@At("HEAD"))
    private void basedefense$palette(float d,CallbackInfo ci){WeatherClient.prepareLightmap(d);}
    @Redirect(method="update",at=@At(value="INVOKE",target="Lnet/minecraft/client/texture/NativeImage;setColor(III)V"))
    private void basedefense$weatherLight(NativeImage image,int x,int y,int color) { image.setColor(x,y,WeatherClient.lightColor(color,x,y)); }
}
