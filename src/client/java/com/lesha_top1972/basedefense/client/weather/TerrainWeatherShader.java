package com.lesha_top1972.basedefense.client.weather;

import net.minecraft.client.MinecraftClient;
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
        float wet=WeatherClient.wetLocal(1),r=WeatherClient.localRain();
        float d=c.getTickDelta();
        var palette=WeatherSky.palette(d);
        float globalRain=WeatherClient.rain(d);
        float shadows=WeatherSky.hasCloudLayer()&&FogVisuals.fog(d)<.15f
                ?Math.max(0,Math.min(1,(palette.sunY()-.10f)/.37f))*(1-globalRain*.80f)*(WeatherClient.quality()==2?.24f:.17f):0;
        if(wet<.035f&&r<.045f&&cutout>=0&&shadows<.005f)return fallback;
        var pos=camera.getPos();
        program.getUniform("WeatherOrigin").set((float)(pos.x%4096),(float)(pos.y%4096),(float)(pos.z%4096));
        program.getUniform("WeatherClock").set(WeatherSky.time(d));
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
