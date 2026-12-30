package com.lesha_top1972.basedefense.client.weather;

import com.mojang.blaze3d.systems.RenderSystem;
import com.lesha_top1972.basedefense.client.fog.FogVisuals;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Camera-centred sky drawn before terrain: moving two-layer clouds, soft horizon, sheet lightning. */
public final class WeatherSky {
    static ShaderProgram program;
    private static float driftX,driftZ;
    static void tick() { driftX+=WeatherClient.windX(1)*.00048f; driftZ+=WeatherClient.windZ(1)*.00048f; }
    static void reset(){driftX=driftZ=0;}
    private static final int[][] FACES={{0,1,3,2},{5,4,6,7},{4,0,2,6},{1,5,7,3},{2,3,7,6},{4,5,1,0}};
    public static boolean replaceClouds(float d) {
        return program!=null && WeatherClient.active() && WeatherClient.quality()>0 &&
                WeatherClient.rain(d)>.055f && FogVisuals.fog(d)<.001f;
    }
    static float day(float d) {
        var w=MinecraftClient.getInstance().world;
        if(w==null)return 0;
        return MathHelper.clamp((float)(Math.cos(w.getSkyAngle(d)*Math.PI*2)*.89+.26),.015f,1);
    }
    static float time(float d) {
        var w=MinecraftClient.getInstance().world;
        return w==null?0:((w.getTime()%240000L)+d)/20f;
    }
    public static void render(MatrixStack matrices,Camera camera,float d) {
        if(!WeatherClient.active()||camera.getSubmersionType()!=CameraSubmersionType.NONE||FogVisuals.fog(d)>.001f) return;
        Matrix4f mat=matrices.peek().getPositionMatrix();
        RenderSystem.depthMask(false); RenderSystem.disableDepthTest(); RenderSystem.disableCull();
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.setShaderColor(1,1,1,1);
        try {
            if(replaceClouds(d)) {
                RenderSystem.setShader(()->program);
                Vec3d cam=camera.getPos();
                float[] fog=RenderSystem.getShaderFogColor();
                float r=WeatherClient.rain(d);
                program.getUniform("Rain").set(r);
                program.getUniform("Day").set(day(d));
                program.getUniform("StormFlash").set(WeatherClient.flash(d));
                program.getUniform("Clock").set(time(d));
                program.getUniform("CameraXZ").set((float)(cam.x%16384)/450f,(float)(cam.z%16384)/450f);
                program.getUniform("Drift").set(driftX,driftZ);
                program.getUniform("Detail").set((float)WeatherClient.quality());
                program.getUniform("Horizon").set(fog[0],fog[1],fog[2]);
                BufferBuilder b=Tessellator.getInstance().getBuffer();
                b.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR);
                for(int[] face:FACES) for(int corner:face) {
                    int x=(corner&1)==0?-1:1,y=(corner&2)==0?-1:1,z=(corner&4)==0?-1:1;
                    // Encode unrotated direction in vertex color, as the provided matrix rotates Position.
                    b.vertex(mat,x*32,y*32,z*32).color((x+1)/2f,(y+1)/2f,(z+1)/2f,1).next();
                }
                BufferRenderer.drawWithGlobalProgram(b.end());
            }
            WeatherGeometry.renderSkyLightning(mat,camera.getPos(),d);
        } finally {
            RenderSystem.defaultBlendFunc();RenderSystem.disableBlend();RenderSystem.enableCull();RenderSystem.depthMask(true);RenderSystem.enableDepthTest();
            RenderSystem.setShaderColor(1,1,1,1);
        }
    }
}
