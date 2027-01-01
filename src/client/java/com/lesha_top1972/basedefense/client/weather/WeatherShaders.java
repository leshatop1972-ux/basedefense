package com.lesha_top1972.basedefense.client.weather;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import com.lesha_top1972.basedefense.client.fog.FogPass;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

final class WeatherShaders {
    static void init() {
        if (FabricLoader.getInstance().isModLoaded("iris") || FabricLoader.getInstance().isModLoaded("optifabric")) return;
        CoreShaderRegistrationCallback.EVENT.register(ctx -> {
            ctx.register(new Identifier("basedefense","weather_sky"),VertexFormats.POSITION_COLOR,p->WeatherSky.program=p);
            ctx.register(new Identifier("basedefense","weather_fog"),VertexFormats.POSITION_TEXTURE,p->FogPass.program=p);
            ctx.register(new Identifier("basedefense","weather_fog_composite"),VertexFormats.POSITION_TEXTURE,p->FogPass.composite=p);
            if(!FabricLoader.getInstance().isModLoaded("sodium")) ctx.register(new Identifier("basedefense","weather_terrain"),VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL,p->TerrainWeatherShader.program=p);
        });
    }
}
