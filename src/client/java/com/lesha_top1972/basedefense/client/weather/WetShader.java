package com.lesha_top1972.basedefense.client.weather;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

final class WetShader {
    static ShaderProgram program;
    static void init() {
        // Do not replace or compete with a third-party shader pipeline.
        if (FabricLoader.getInstance().isModLoaded("iris") || FabricLoader.getInstance().isModLoaded("optifabric")) return;
        CoreShaderRegistrationCallback.EVENT.register(ctx -> ctx.register(
                new Identifier("basedefense","weather_wet"),VertexFormats.POSITION_COLOR_TEXTURE,p->program=p));
    }
}
