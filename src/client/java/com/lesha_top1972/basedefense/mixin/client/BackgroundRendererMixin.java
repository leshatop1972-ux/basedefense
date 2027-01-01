package com.lesha_top1972.basedefense.mixin.client;

import com.lesha_top1972.basedefense.client.fog.FogVisuals;
import com.lesha_top1972.basedefense.client.weather.WeatherClient;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.CameraSubmersionType;
import net.minecraft.client.render.FogShape;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BackgroundRenderer.class)
public abstract class BackgroundRendererMixin {

    @Shadow
    private static float red;
    @Shadow
    private static float green;
    @Shadow
    private static float blue;

    @Inject(method = "render", at = @At("TAIL"))
    private static void basedefense$eventColor(Camera camera, float tickDelta, ClientWorld world, int viewDistance,
                                               float skyDarkness, CallbackInfo ci) {
        if (camera.getSubmersionType() != CameraSubmersionType.NONE) {
            return;
        }
        Vec3d vanilla = new Vec3d(red, green, blue);
        Vec3d c = FogVisuals.tint(WeatherClient.tint(vanilla,tickDelta),tickDelta);
        FogVisuals.sceneColor(c);
        red = (float) c.x;
        green = (float) c.y;
        blue = (float) c.z;
        RenderSystem.clearColor(red, green, blue, 0.0f);
    }

    @Inject(method = "applyFog", at = @At("TAIL"))
    private static void basedefense$eventFog(Camera camera, BackgroundRenderer.FogType fogType, float viewDistance,
                                             boolean thickFog, float tickDelta, CallbackInfo ci) {
        if (camera.getSubmersionType() != CameraSubmersionType.NONE) {
            return;
        }
        float mist=WeatherClient.mist(tickDelta);
        if (FogVisuals.fog(tickDelta)<=0 && mist>0 && fogType == BackgroundRenderer.FogType.FOG_TERRAIN) {
            float end=RenderSystem.getShaderFogEnd();
            float start=RenderSystem.getShaderFogStart();
            // Preserve the player's render-distance. Weather only nudges the far haze.
            float strength=mist*mist;
            float limit=end*(1f-.16f*strength);
            float whiteout=WeatherClient.blizzard(tickDelta)*WeatherClient.exposure(tickDelta);
            // Snow storms are the exception: a genuine moving whiteout, not the rain haze.
            limit=net.minecraft.util.math.MathHelper.lerp(whiteout,limit,Math.min(limit,64f));
            RenderSystem.setShaderFogEnd(limit);
            RenderSystem.setShaderFogStart(Math.min(start*(1f-.20f*strength),limit*(.95f-.75f*whiteout)));
        }
        if (FogVisuals.fog(tickDelta) <= 0f) return;
        RenderSystem.setShaderFogStart(FogVisuals.fogStart(tickDelta, RenderSystem.getShaderFogStart()));
        RenderSystem.setShaderFogEnd(FogVisuals.fogEnd(tickDelta, RenderSystem.getShaderFogEnd()));
        RenderSystem.setShaderFogShape(FogShape.SPHERE);
    }
}
