package com.lesha_top1972.basedefense.client.weather;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import com.lesha_top1972.basedefense.weather.WeatherModel;
import com.lesha_top1972.basedefense.client.fog.FogPass;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

final class WetShader {
    static ShaderProgram program;
    static void init() {
        if (FabricLoader.getInstance().isModLoaded("iris") || FabricLoader.getInstance().isModLoaded("optifabric")) return;
        CoreShaderRegistrationCallback.EVENT.register(ctx -> {
            ctx.register(new Identifier("basedefense","weather_wet"),VertexFormats.POSITION_COLOR_TEXTURE,p->program=p);
            ctx.register(new Identifier("basedefense","weather_clouds"),VertexFormats.POSITION_COLOR,WeatherSky::registerCloud);
            ctx.register(new Identifier("basedefense","weather_sky"),VertexFormats.POSITION_COLOR,p->WeatherSky.program=p);
            ctx.register(new Identifier("basedefense","weather_fog"),VertexFormats.POSITION_TEXTURE,p->FogPass.program=p);
            ctx.register(new Identifier("basedefense","weather_fog_composite"),VertexFormats.POSITION_TEXTURE,p->FogPass.composite=p);
            if(!FabricLoader.getInstance().isModLoaded("sodium")) ctx.register(new Identifier("basedefense","weather_terrain"),VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL,p->TerrainWeatherShader.program=p);
        });
    }
    static void update(float d,float rain) {
        program.getUniform("SkyDay").set(WeatherSky.day(d));
        program.getUniform("StormFlash").set(WeatherClient.flash(d));
        double time=(MinecraftClient.getInstance().world.getTime()+(double)d)/20.0,tau=2*Math.PI;
        program.getUniform("RipplePhase").set((float)WeatherModel.wrap(time*1.14+.24,1),(float)WeatherModel.wrap(time*.93+.64,1));
        program.getUniform("ReflectionPhase").set((float)WeatherModel.wrap(time*2.7,tau),
                (float)WeatherModel.wrap(time*.28,tau),(float)WeatherModel.wrap(time*.17,tau));
        program.getUniform("SkyCover").set(rain);
        var palette=WeatherSky.palette(d);
        program.getUniform("Twilight").set(palette.twilight());
        program.getUniform("StormViolet").set(palette.violet());
        program.getUniform("Dawn").set(palette.dawn());
        program.getUniform("Wind").set(WeatherClient.windX(d),WeatherClient.windZ(d));
    }
}
