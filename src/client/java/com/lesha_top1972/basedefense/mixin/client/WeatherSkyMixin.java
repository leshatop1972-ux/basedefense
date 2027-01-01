package com.lesha_top1972.basedefense.mixin.client;
import com.lesha_top1972.basedefense.client.weather.WeatherSky;
import com.lesha_top1972.basedefense.client.weather.TerrainWeatherShader;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(WorldRenderer.class)
public abstract class WeatherSkyMixin {
    @Shadow private int ticks;
    @Inject(method="renderSky(Lnet/minecraft/client/util/math/MatrixStack;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V",at=@At("TAIL"))
    private void basedefense$cloudFront(MatrixStack stack,Matrix4f projection,float d,Camera camera,boolean thickFog,Runnable fog,CallbackInfo ci) {
        TerrainWeatherShader.cloudFrame(ticks,!thickFog);
        if(!thickFog) WeatherSky.render(stack,camera,d);
    }
    @Inject(method="renderClouds(Lnet/minecraft/client/util/math/MatrixStack;Lorg/joml/Matrix4f;FDDD)V",at=@At("HEAD"),cancellable=true)
    private void basedefense$clouds(MatrixStack stack,Matrix4f projection,float d,double x,double y,double z,CallbackInfo ci) {
        if(WeatherSky.hideClouds(d)) ci.cancel();
    }
    @Inject(method="renderLayer",at=@At("HEAD"))
    private void basedefense$terrainStart(RenderLayer layer,MatrixStack stack,double x,double y,double z,Matrix4f projection,CallbackInfo ci) {
        TerrainWeatherShader.terrain(layer==RenderLayer.getSolid()||layer==RenderLayer.getCutout()||layer==RenderLayer.getCutoutMipped()||layer==RenderLayer.getTranslucent());
    }
    @Inject(method="renderLayer",at=@At("TAIL"))
    private void basedefense$terrainEnd(RenderLayer layer,MatrixStack stack,double x,double y,double z,Matrix4f projection,CallbackInfo ci) {
        TerrainWeatherShader.terrain(false);
    }
}
