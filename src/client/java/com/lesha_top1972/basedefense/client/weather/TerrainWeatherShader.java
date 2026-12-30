package com.lesha_top1972.basedefense.client.weather;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.CameraSubmersionType;

/** Optional terrain material shader, only inside the three vanilla opaque/cutout chunk layers. */
public final class TerrainWeatherShader {
    static ShaderProgram program;
    private static boolean inTerrain;
    public static void terrain(boolean enabled) { inTerrain=enabled; }
    public static boolean available() {
        return program!=null && WeatherClient.active() && WeatherClient.quality()>0;
    }
    public static ShaderProgram select(ShaderProgram fallback,float cutout) {
        if(!inTerrain||!available()) return fallback;
        var c=MinecraftClient.getInstance();
        var camera=c.gameRenderer.getCamera();
        if(camera.getSubmersionType()!=CameraSubmersionType.NONE) return fallback;
        float wet=WeatherClient.wetLocal(1),r=WeatherClient.localRain();
        if(wet<.035f&&r<.045f&&cutout>=0) return fallback;
        float d=c.getTickDelta();
        var pos=camera.getPos();
        program.getUniform("WeatherOrigin").set((float)(pos.x%4096),(float)(pos.y%4096),(float)(pos.z%4096));
        program.getUniform("WeatherClock").set(WeatherSky.time(d));
        program.getUniform("WeatherWet").set(wet);
        program.getUniform("WeatherRain").set(r);
        var palette=WeatherSky.palette(d);
        program.getUniform("SunDir").set(palette.sunX(),palette.sunY(),0);
        program.getUniform("WeatherDay").set(palette.day());
        program.getUniform("Twilight").set(palette.twilight());
        program.getUniform("StormViolet").set(palette.violet());
        program.getUniform("WeatherFlash").set(WeatherClient.flash(d));
        program.getUniform("Cutout").set(cutout);
        return program;
    }
}
