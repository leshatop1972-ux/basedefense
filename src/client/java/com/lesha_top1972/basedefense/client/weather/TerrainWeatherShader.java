package com.lesha_top1972.basedefense.client.weather;

import net.minecraft.client.MinecraftClient;
import com.lesha_top1972.basedefense.weather.WeatherModel;
import com.mojang.blaze3d.systems.RenderSystem;
import com.lesha_top1972.basedefense.client.fog.FogVisuals;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.CameraSubmersionType;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.util.Identifier;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;

/** Optional terrain material shader for vanilla opaque/cutout/translucent layers. */
public final class TerrainWeatherShader {
    static ShaderProgram program;
    private static boolean inTerrain;
    private static int oldNoise;
    private static final Identifier VANILLA_CLOUDS=new Identifier("minecraft","textures/environment/clouds.png");
    private static int cloudsTick;
    private static boolean skyVisible;
    public static void cloudFrame(int ticks,boolean visible){cloudsTick=ticks;skyVisible=visible;}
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
        float height=c.world.getDimensionEffects().getCloudsHeight();
        boolean clouds=skyVisible&&WeatherSky.enabled()&&Float.isFinite(height)
                &&c.options.getCloudRenderModeValue()!=CloudRenderMode.OFF
                &&(!(camera.getFocusedEntity() instanceof LivingEntity entity)
                    ||(!entity.hasStatusEffect(StatusEffects.BLINDNESS)&&!entity.hasStatusEffect(StatusEffects.DARKNESS)));
        float shadows=clouds?WeatherModel.cloudShadow(palette.sunY(),globalRain,FogVisuals.fog(d),WeatherClient.quality()):0;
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
        // 12 blocks per vanilla cloud texel, 256 texels per tile; match renderer ticks and Z bias.
        if(shadows>.002f)RenderSystem.setShaderTexture(1,VANILLA_CLOUDS);
        program.getUniform("CloudPhase").set((float)WeatherModel.wrap((pos.x+(cloudsTick+d)*.03f)/3072.0,1),
                (float)WeatherModel.wrap((pos.z/12.0+.33f)/256.0,1));
        program.getUniform("CloudHeight").set(Float.isFinite(height)?height+.33f-(float)pos.y:0);
        program.getUniform("ShadowStrength").set(shadows);
        program.getUniform("SunDir").set(palette.sunX(),palette.sunY(),0);
        program.getUniform("WeatherDay").set(palette.day());
        program.getUniform("Twilight").set(palette.twilight());
        program.getUniform("StormViolet").set(palette.violet());
        program.getUniform("WeatherFlash").set(WeatherClient.flash(d));
        program.getUniform("Cutout").set(cutout);
        return program;
    }
}
