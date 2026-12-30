package com.lesha_top1972.basedefense.client.weather;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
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
            ctx.register(new Identifier("basedefense","weather_sky"),VertexFormats.POSITION_COLOR,p->WeatherSky.program=p);
            if(!FabricLoader.getInstance().isModLoaded("sodium")) ctx.register(new Identifier("basedefense","weather_terrain"),VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL,p->TerrainWeatherShader.program=p);
        });
    }
    static void update(float d,float rain) {
        program.getUniform("SkyDay").set(WeatherSky.day(d));
        program.getUniform("StormFlash").set(WeatherClient.flash(d));
        program.getUniform("Clock").set(WeatherSky.time(d));
    }
}
