package com.lesha_top1972.basedefense.client.weather;

import com.lesha_top1972.basedefense.weather.Atmosphere;
import com.lesha_top1972.basedefense.client.fog.FogPass;
import com.lesha_top1972.basedefense.weather.WeatherModel;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.option.ParticlesMode;

public final class WeatherClient {
    private static ClientWorld world;
    private static boolean synced;
    private static float targetRain, targetWet, targetX, targetZ;
    private static float rain, wet, wx, wz, prevRain, prevWet, prevX, prevZ;
    private static float exposure = 1, biomeRain = 1;
    private static float flash, prevFlash;
    public static void init() {
        WeatherOptions.init();
        WetShader.init();
        ClientPlayNetworking.registerGlobalReceiver(Atmosphere.SYNC, (client, handler, buf, sender) -> {
            float a = buf.readFloat(), b = buf.readFloat(), x = buf.readFloat(), z = buf.readFloat();
            client.execute(() -> {
                if (client.getNetworkHandler() != handler) return;
                targetRain = WeatherModel.clamp(a); targetWet = WeatherModel.clamp(b);
                targetX = MathHelper.clamp(x,-1,1); targetZ = MathHelper.clamp(z,-1,1);
                if (!synced) { rain = prevRain = targetRain; wet = prevWet = targetWet; wx = prevX = targetX; wz = prevZ = targetZ; }
                synced = true;
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(Atmosphere.THUNDER, (client, handler, buf, sender) -> {
            double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble(); long seed = buf.readLong();
            client.execute(() -> {
                if (client.getNetworkHandler() == handler && active() && client.player != null) {
                    Vec3d pos = new Vec3d(x,y,z);
                    WeatherGeometry.bolt(pos, seed); WeatherAudio.thunder(pos, false);
                    flash = Math.max(flash, .65f);
                }
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            synced = false; world = null; reset(); FogPass.release();
            targetRain = targetWet = targetX = targetZ = 0;
        });
        ClientTickEvents.END_CLIENT_TICK.register(WeatherClient::tick);
        WorldRenderEvents.LAST.register(ctx -> {
            ctx.profiler().push("basedefense_weather");
            try {WeatherGeometry.render(ctx);} finally {ctx.profiler().pop();}
            FogPass.render(ctx);
        });
    }
    private static void reset() {
        WeatherAudio.reset(); WeatherGeometry.reset(); WeatherSky.reset(); flash = prevFlash = 0;
        exposure = biomeRain = 1;
    }
    private static void tick(MinecraftClient c) {
        if (world != c.world) { reset(); world = c.world; rain = prevRain = targetRain; wet = prevWet = targetWet; }
        if (!active() || c.player == null) return;
        prevRain = rain; prevWet = wet; prevX = wx; prevZ = wz; prevFlash = flash;
        rain = WeatherModel.approach(rain, targetRain, .012f); wet = WeatherModel.approach(wet, targetWet, .004f);
        wx += (targetX - wx) * .15f; wz += (targetZ - wz) * .15f;
        if(rain<.055f) wx=wz=0;
        flash *= .79f;
        flash=Math.max(flash,WeatherGeometry.boltFlash());
        BlockPos pos = BlockPos.ofFloored(c.gameRenderer.getCamera().getPos());
        if ((rain>.025f||wet>.04f) && c.world.getTime() % 5 == 0) {
            float e = 0;
            for (int x = -2; x <= 2; x += 2) for (int z = -2; z <= 2; z += 2) if (c.world.isSkyVisible(pos.add(x,0,z))) e += 1f/9;
            exposure += (e - exposure) * .40f;
            biomeRain += ((Atmosphere.rainyBiome(c.world,pos) ? 1f : 0) - biomeRain) * .35f;
        }
        WeatherSky.tick(); WeatherGeometry.tick(c); WeatherAudio.tick(c);
    }
    public static void realThunder(double x,double y,double z) { WeatherAudio.thunder(new Vec3d(x,y,z),false); }
    public static boolean active() {
        MinecraftClient c = MinecraftClient.getInstance();
        return synced && WeatherOptions.quality != WeatherOptions.Quality.VANILLA && c.world != null && c.world.getRegistryKey().equals(World.OVERWORLD);
    }
    public static int quality() {
        if (WeatherOptions.quality == WeatherOptions.Quality.LIGHT || WeatherOptions.quality == WeatherOptions.Quality.VANILLA) return 0;
        MinecraftClient c = MinecraftClient.getInstance();
        if (WeatherOptions.quality == WeatherOptions.Quality.CINEMATIC) return 2;
        if (c.options.getParticles().getValue() == ParticlesMode.MINIMAL) return 0;
        return c.options.getGraphicsMode().getValue() == GraphicsMode.FAST ? 0 : 1;
    }
    public static float rain(float d) { return active() ? MathHelper.lerp(d,prevRain,rain) : 0; }
    public static float wet(float d) { return active() ? MathHelper.lerp(d,prevWet,wet) : 0; }
    public static float windX(float d) { return MathHelper.lerp(d,prevX,wx); }
    public static float windZ(float d) { return MathHelper.lerp(d,prevZ,wz); }
    public static float wind() { return (float)Math.sqrt(wx*wx+wz*wz); }
    public static float exposure() { return exposure; }
    public static float localRain() { return rain(1) * biomeRain; }
    public static float wetLocal(float d) { return wet(d)*biomeRain; }
    public static float precipitationBiome() { return biomeRain; }
    public static float flash(float d) {
        return active() && !MinecraftClient.getInstance().options.getHideLightningFlashes().getValue() ? MathHelper.lerp(d,prevFlash,flash) : 0;
    }
    public static float mist(float d) { return rain(d)*biomeRain * (.48f + .52f * exposure); }
    public static Vec3d tint(Vec3d color, float d) {
        float r = mist(d);
        if (r <= 0) return color;
        double grey = color.x*.24+color.y*.56+color.z*.20;
        Vec3d cold = new Vec3d(grey*.88,grey*.97,grey*1.08);
        Vec3d tinted = color.lerp(cold, r*.38);
        return tinted.lerp(new Vec3d(.72,.80,.92),flash(d)*.26);
    }
    public static int lightColor(int abgr, int block, int sky) {
        float r = mist(1);
        if (r <= 0) return abgr;
        float a = r * (sky / 15f) * (1 - block / 19f) * .13f;
        float f = flash(1) * (sky / 15f) * .43f;
        int red = MathHelper.clamp((int)((abgr & 255)*(1-a)+255*f),0,255);
        int green = MathHelper.clamp((int)(((abgr>>8)&255)*(1-a*.68f)+255*f),0,255);
        int blue = MathHelper.clamp((int)(((abgr>>16)&255)*(1-a*.35f)+255*f),0,255);
        return (abgr & 0xff000000) | blue<<16 | green<<8 | red;
    }
}
