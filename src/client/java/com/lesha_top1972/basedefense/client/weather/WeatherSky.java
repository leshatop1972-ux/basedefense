package com.lesha_top1972.basedefense.client.weather;

import com.mojang.blaze3d.systems.RenderSystem;
import com.lesha_top1972.basedefense.client.fog.FogVisuals;
import com.lesha_top1972.basedefense.client.atmosphere.AmbientScene;
import net.minecraft.client.MinecraftClient;
import com.lesha_top1972.basedefense.weather.SkyPalette;
import com.lesha_top1972.basedefense.weather.WeatherModel;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.util.Identifier;
import net.minecraft.client.render.*;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Camera-centred atmospheric sky. Minecraft renders its own square clouds separately. */
public final class WeatherSky {
    static ShaderProgram program;
    static final Identifier CLOUD_NOISE=new Identifier("basedefense","textures/environment/cloud_volume.png");
    private static float driftX,driftZ;
    private static ClientWorld paletteWorld;
    private static long paletteTime,paletteCelestial;
    private static float paletteDelta,paletteRain,paletteSnow;
    private static SkyPalette.Sample cached;
    static void tick() { driftX+=WeatherClient.windX(1)*.00048f; driftZ+=WeatherClient.windZ(1)*.00048f; }
    static void reset(){driftX=driftZ=0;paletteWorld=null;cached=null;TerrainWeatherShader.cloudFrame(0,false);}
    // Integrated movement prevents noise jumping when gust strength changes.
    public static float fogDriftX(){return driftX*12f;}
    public static float fogDriftZ(){return driftZ*12f;}
    private static final int[][] FACES={{0,1,3,2},{5,4,6,7},{4,0,2,6},{1,5,7,3},{2,3,7,6},{4,5,1,0}};
    /** Capability check; does not imply that the ordinary sky is being replaced. */
    public static boolean enabled() {
        return program!=null && WeatherClient.quality()>0 &&
                (WeatherClient.active()||FogVisuals.fog(1)>.001f);
    }
    /** Only the event palette can change the ordinary horizon/lightmap, not the clear sunrise or sunset. */
    static float paletteStrength(float d) {
        return enabled()?WeatherModel.skyPaletteStrength(WeatherClient.rain(d),FogVisuals.fog(d)):0;
    }
    private static boolean cameraAllows(Camera camera) {
        return camera.getSubmersionType()==CameraSubmersionType.NONE &&
                (!(camera.getFocusedEntity() instanceof LivingEntity entity) ||
                  (!entity.hasStatusEffect(StatusEffects.BLINDNESS)&&!entity.hasStatusEffect(StatusEffects.DARKNESS)));
    }
    public static boolean hideClouds(float d) {
        // The maximum-density event still obscures the entire sky. Never replace
        // the vanilla mesh, shape, height, texture or cloud quality in normal weather.
        return enabled() && cameraAllows(MinecraftClient.getInstance().gameRenderer.getCamera())
                && FogVisuals.fog(d)>.95f;
    }
    public static SkyPalette.Sample palette(float d) {
        var w=MinecraftClient.getInstance().world;
        if(w==null)return SkyPalette.sample(0,0,0);
        float rain=WeatherClient.rain(d), snow=WeatherClient.snowBlend(d);
        long time=w.getTime(),celestial=w.getTimeOfDay();
        if(cached==null||w!=paletteWorld||time!=paletteTime||celestial!=paletteCelestial||d!=paletteDelta||rain!=paletteRain||snow!=paletteSnow) {
            var p=SkyPalette.sample(w.getSkyAngle(d),rain,time);
            cached=new SkyPalette.Sample(p.sunX(),p.sunY(),p.day(),p.twilight(),p.dawn(),p.violet()*(1-snow));
            paletteWorld=w;paletteTime=time;paletteCelestial=celestial;paletteDelta=d;paletteRain=rain;paletteSnow=snow;
        }
        return cached;
    }
    public static float day(float d) {return palette(d).day();}
    public static float time(float d) {
        var w=MinecraftClient.getInstance().world;
        return w==null?0:((w.getTime()%240000L)+d)/20f;
    }
    public static void render(MatrixStack matrices,Camera camera,float d) {
        if(!cameraAllows(camera))return;
        boolean supported=enabled();
        float r=WeatherClient.rain(d),eternal=FogVisuals.fog(d),flash=WeatherClient.flash(d);
        float severe=supported?WeatherModel.skyWeather(r):0;
        float fogMask=supported?WeatherModel.skyFog(eternal):0;
        float aurora=supported?AmbientScene.aurora(d):0,anomaly=supported?AmbientScene.anomaly(d):0;
        boolean overlay=supported&&(severe>.0001f||fogMask>.0001f||flash>.0001f||aurora>.001f||anomaly>.001f);
        boolean lightning=WeatherClient.active()&&eternal<.62f&&WeatherGeometry.skyLightningVisible();
        // No shader draw, state change, geometry or texture binding on an ordinary day/night.
        if(!overlay&&!lightning)return;
        Matrix4f mat=matrices.peek().getPositionMatrix();
        RenderSystem.depthMask(false); RenderSystem.disableDepthTest(); RenderSystem.disableCull();
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.setShaderColor(1,1,1,1);
        int oldTexture=RenderSystem.getShaderTexture(0);
        try {
            if(overlay) {
                Vec3d cam=camera.getPos();
                Vec3d fog=FogVisuals.sceneColor();
                var palette=palette(d);
                RenderSystem.setShader(()->program);
                RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
                program.getUniform("Rain").set(r);
                program.getUniform("Snow").set(WeatherClient.localSnow(d));
                program.getUniform("Day").set(palette.day());
                program.getUniform("Twilight").set(palette.twilight());
                program.getUniform("StormViolet").set(palette.violet());
                program.getUniform("SunDir").set(palette.sunX(),palette.sunY(),0f);
                program.getUniform("StormFlash").set(flash);
                program.getUniform("WeatherSkyStrength").set(severe);
                program.getUniform("Clock").set(time(d));
                program.getUniform("CameraXZ").set((float)(cam.x%12288)/450f,(float)(cam.z%12288)/450f);
                program.getUniform("CameraHeight").set((float)cam.y);
                RenderSystem.setShaderTexture(0,CLOUD_NOISE);
                program.getUniform("Horizon").set((float)fog.x,(float)fog.y,(float)fog.z);
                program.getUniform("Eternal").set(eternal);
                program.getUniform("Aurora").set(aurora*(1-palette.day()));
                program.getUniform("Anomaly").set(anomaly);
                program.getUniform("AnomalyKind").set(AmbientScene.anomalyKind());
                cube(mat);
            }
            RenderSystem.setShaderTexture(0,oldTexture);
            if(lightning) WeatherGeometry.renderSkyLightning(mat,camera.getPos(),d);
        } finally {
            RenderSystem.setShaderTexture(0,oldTexture);
            RenderSystem.defaultBlendFunc();RenderSystem.disableBlend();RenderSystem.enableCull();RenderSystem.depthMask(true);RenderSystem.enableDepthTest();
            RenderSystem.setShaderColor(1,1,1,1);
        }
    }

    private static void cube(Matrix4f mat) {
        BufferBuilder b=Tessellator.getInstance().getBuffer();
        b.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR);
        for(int[] face:FACES) for(int corner:face) {
            int x=(corner&1)==0?-1:1,y=(corner&2)==0?-1:1,z=(corner&4)==0?-1:1;
            // Encode unrotated direction in vertex color, as the provided matrix rotates Position.
            b.vertex(mat,x*32,y*32,z*32).color((x+1)/2f,(y+1)/2f,(z+1)/2f,1).next();
        }
        BufferRenderer.drawWithGlobalProgram(b.end());
    }
}
