package com.lesha_top1972.basedefense.client.fog;

import com.lesha_top1972.basedefense.client.weather.WeatherClient;
import com.lesha_top1972.basedefense.client.atmosphere.AmbientScene;
import com.lesha_top1972.basedefense.client.weather.WeatherSky;
import com.mojang.blaze3d.systems.RenderSystem;
import com.lesha_top1972.basedefense.weather.WeatherModel;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.*;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.slf4j.LoggerFactory;

/**
 * Depth-resolved aerial perspective after the world, before the hand/HUD.
 * Render fog only into a separate color attachment, then alpha-composite it.
 * No sampling an attachment of the destination framebuffer or color copy.
 * The event alone gets bounded depth-limited volume integration.
 */
public final class FogPass {
    public static ShaderProgram program, composite;
    private static Framebuffer layer;
    private static final Identifier VOLUME_NOISE=new Identifier("basedefense","textures/environment/cloud_volume.png");
    private static boolean failed;
    private static int idle;
    private static final Matrix4f inverseProjection=new Matrix4f(), inverseView=new Matrix4f();
    private FogPass() {}
    public static void release() {
        if(layer!=null){layer.delete();layer=null;}
        idle=0;
    }
    public static void render(WorldRenderContext ctx) {
        var mc=MinecraftClient.getInstance();
        float d=ctx.tickDelta(), eternal=FogVisuals.fog(d), mist=WeatherModel.haze(WeatherClient.mist(d));
        float snowStorm=WeatherClient.blizzard(d);
        int q=WeatherClient.quality();
        float dungeon=AmbientScene.dungeon(d);
        var palette=WeatherSky.palette(d);
        float scattering=WeatherClient.active()?FogLightVolume.scattering(d,palette.day()):0f;
        // Respect fog/blindness of fluids, effects and third-party/Fabulous render pipelines.
        boolean effect=ctx.camera().getFocusedEntity() instanceof LivingEntity living &&
                (living.hasStatusEffect(StatusEffects.BLINDNESS)||living.hasStatusEffect(StatusEffects.DARKNESS));
        if(failed||program==null||composite==null||q==0||ctx.advancedTranslucency()||ctx.matrixStack()==null||
                ctx.camera().getSubmersionType()!=CameraSubmersionType.NONE||effect||
                (eternal<.012f&&mist<=0&&snowStorm<.001f&&dungeon<.015f&&scattering<.005f)) {
            if(layer!=null&&++idle>=240) release();
            return;
        }
        Framebuffer main=mc.getFramebuffer();
        if(main.getDepthAttachment()<=0||main.textureWidth<1||main.textureHeight<1)return;
        // Thin distant weather haze can be half-res. Dense event fog/full cinema keep crisp silhouettes.
        int divisor=q==2||eternal>.12f?1:2;
        int w=Math.max(1,(main.textureWidth+divisor-1)/divisor),h=Math.max(1,(main.textureHeight+divisor-1)/divisor);
        int oldTexture=RenderSystem.getShaderTexture(0),oldLight=RenderSystem.getShaderTexture(1),oldNoise=RenderSystem.getShaderTexture(2);
        ShaderProgram oldShader=RenderSystem.getShader();
        idle=0;
        ctx.profiler().push("basedefense_fog");
        try {
            if(layer==null||layer.textureWidth!=w||layer.textureHeight!=h){
                release();
                layer=new SimpleFramebuffer(w,h,false,MinecraftClient.IS_SYSTEM_MAC);
                layer.setTexFilter(divisor==1?9728:9729);
            }
            inverseProjection.set(ctx.projectionMatrix()).invert();
            inverseView.set(ctx.matrixStack().peek().getPositionMatrix()).invert();
            var cam=ctx.camera().getPos();
            Vec3d col=FogVisuals.sceneColor();
            int lightTexture=eternal>.012f||scattering>.005f||dungeon>.015f?FogLightVolume.upload():0;
            layer.beginWrite(true);
            RenderSystem.disableDepthTest(); RenderSystem.depthMask(false); RenderSystem.disableCull();
            RenderSystem.disableBlend();
            RenderSystem.setShader(()->program);
            RenderSystem.setShaderTexture(0,main.getDepthAttachment());
            RenderSystem.setShaderTexture(1,lightTexture);
            RenderSystem.setShaderTexture(2,VOLUME_NOISE);
            program.getUniform("LightOrigin").set(FogLightVolume.relativeX(cam.x),FogLightVolume.relativeY(cam.y),FogLightVolume.relativeZ(cam.z));
            program.getUniform("HasLightVolume").set(lightTexture>0?1f:0f);
            program.getUniform("InverseProjection").set(inverseProjection);
            program.getUniform("InverseView").set(inverseView);
            program.getUniform("CameraOrigin").set((float)(cam.x%8192),(float)cam.y,(float)(cam.z%8192));
            program.getUniform("MistColor").set((float)col.x,(float)col.y,(float)col.z);
            program.getUniform("Weather").set(mist);
            program.getUniform("SnowStorm").set(snowStorm);
            program.getUniform("Eternal").set(eternal);
            program.getUniform("LocalLight").set(FogVisuals.light(d));
            program.getUniform("Visibility").set(FogVisuals.eventRange(d));
            program.getUniform("Clock").set(WeatherSky.time(d));
            double time=(mc.world.getTime()+(double)d)/20.0;
            program.getUniform("WeatherNoiseOrigin").set(
                    (float)WeatherModel.wrap(cam.x*.083+WeatherSky.fogDriftX()+time*.014,3200),
                    (float)WeatherModel.wrap(cam.z*.083+WeatherSky.fogDriftZ()-time*.009,3200));
            program.getUniform("Flash").set(WeatherClient.flash(d));
            program.getUniform("Exposure").set(WeatherClient.exposure(d));
            program.getUniform("Dungeon").set(dungeon);
            program.getUniform("Scattering").set(scattering);
            program.getUniform("SunDir").set(palette.sunX(),palette.sunY(),0f);
            program.getUniform("Daylight").set(palette.day()*(1-.82f*WeatherClient.rain(d)));
            program.getUniform("Twilight").set(palette.twilight());
            program.getUniform("Detail").set((float)q);
            quad();
            main.beginWrite(true);
            RenderSystem.setShader(()->composite);
            RenderSystem.setShaderTexture(0,layer.getColorAttachment());
            RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc();
            quad();
        } catch(RuntimeException ex) {
            failed=true;
            LoggerFactory.getLogger("BaseDefense Atmosphere").warn("Depth fog unavailable; using distance fog",ex);
            release();
        } finally {
            main.beginWrite(true);
            RenderSystem.setShaderTexture(0,oldTexture);
            RenderSystem.setShaderTexture(1,oldLight);RenderSystem.setShaderTexture(2,oldNoise);
            if(oldShader!=null) RenderSystem.setShader(()->oldShader);
            RenderSystem.disableBlend();RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);RenderSystem.enableDepthTest();RenderSystem.enableCull();
            ctx.profiler().pop();
        }
    }
    private static void quad() {
        var b=Tessellator.getInstance().getBuffer();
        b.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE);
        b.vertex(-1,-1,0).texture(0,0).next();
        b.vertex(1,-1,0).texture(1,0).next();
        b.vertex(1,1,0).texture(1,1).next();
        b.vertex(-1,1,0).texture(0,1).next();
        BufferRenderer.drawWithGlobalProgram(b.end());
    }
}
