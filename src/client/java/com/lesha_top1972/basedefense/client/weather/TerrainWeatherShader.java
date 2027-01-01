package com.lesha_top1972.basedefense.client.weather;

import net.minecraft.client.MinecraftClient;
import com.lesha_top1972.basedefense.weather.WeatherModel;
import com.mojang.blaze3d.systems.RenderSystem;
import com.lesha_top1972.basedefense.client.fog.FogVisuals;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.CameraSubmersionType;

/** Optional terrain material shader, only inside the three vanilla opaque/cutout chunk layers. */
public final class TerrainWeatherShader {
    static ShaderProgram program;
    private static boolean inTerrain;
    private static int oldNoise;
    public static void terrain(boolean enabled) {
        if(enabled&&!inTerrain)oldNoise=RenderSystem.getShaderTexture(1);
        if(!enabled&&inTerrain)RenderSystem.setShaderTexture(1,oldNoise);
        inTerrain=enabled;
    }
    public static boolean available() {
        return program!=null && WeatherClient.active() && WeatherClient.quality()>0;
    }
    public static ShaderProgram select(ShaderProgram fallback,float cutout) {
        if(!inTerrain||!available()) return fallback;
        var c=MinecraftClient.getInstance();
        var camera=c.gameRenderer.getCamera();
        if(camera.getSubmersionType()!=CameraSubmersionType.NONE) return fallback;
        float d=c.getTickDelta();
        float wet=WeatherClient.wetLocal(d),r=WeatherClient.localRain(d);
        var palette=WeatherSky.palette(d);
        float globalRain=WeatherClient.rain(d);
        float shadows=WeatherSky.hasCloudLayer()?WeatherModel.cloudShadow(palette.sunY(),globalRain,FogVisuals.fog(d),WeatherClient.quality()):0;
        if(wet<.035f&&r<.045f&&cutout>=0&&shadows<.005f)return fallback;
        var pos=camera.getPos();
        // Use precise CPU phases instead of moving a wrapped 4096-block coordinate
        // through a nonperiodic shader. Water and surface grain stay world-locked.
        double time=(c.world.getTime()+(double)d)/20.0, tau=2*Math.PI;
        program.getUniform("SurfaceOrigin").set(
                (float)WeatherModel.wrap(pos.x*1.7,4096),(float)WeatherModel.wrap(pos.z*1.7,4096),
                (float)WeatherModel.wrap(pos.x*.79,1),(float)WeatherModel.wrap(pos.z*.79,1));
        program.getUniform("WaterPhase").set(
                (float)WeatherModel.wrap(pos.x*8.7+pos.z*4.6+time*3.3,tau),
                (float)WeatherModel.wrap(pos.z*7.2-pos.x*3.1-time*2.7,tau),
                (float)WeatherModel.wrap(time*5.1,tau));
        program.getUniform("WeatherWet").set(wet);
        program.getUniform("WeatherRain").set(r);
        RenderSystem.setShaderTexture(1,WeatherSky.CLOUD_NOISE);
        program.getUniform("CloudOrigin").set((float)(pos.x%196608),(float)pos.y,(float)(pos.z%196608));
        program.getUniform("CloudOffset").set(WeatherSky.cloudOffsetX(d),WeatherSky.cloudOffsetZ(d));
        program.getUniform("CloudRain").set(globalRain);
        program.getUniform("ShadowStrength").set(shadows);
        program.getUniform("ShadowDetail").set((float)WeatherClient.quality());
        program.getUniform("SunDir").set(palette.sunX(),palette.sunY(),0);
        program.getUniform("WeatherDay").set(palette.day());
        program.getUniform("Twilight").set(palette.twilight());
        program.getUniform("StormViolet").set(palette.violet());
        program.getUniform("WeatherFlash").set(WeatherClient.flash(d));
        program.getUniform("Cutout").set(cutout);
        return program;
    }
}
