package com.lesha_top1972.basedefense.client.weather;

import com.lesha_top1972.basedefense.weather.Atmosphere;
import com.lesha_top1972.basedefense.client.atmosphere.AmbientScene;
import com.lesha_top1972.basedefense.client.fog.FogPass;
import com.lesha_top1972.basedefense.weather.WeatherModel;
import com.lesha_top1972.basedefense.weather.SkyPalette;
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
    private static boolean synced,forcedSnow,visualsRunning;
    private static float targetRain, targetWet, targetX, targetZ;
    private static float rain, wet, wx, wz, prevRain, prevWet, prevX, prevZ;
    private static float exposure = 1, biomeRain, biomeSnow, prevExposure = 1, prevBiomeRain, prevBiomeSnow;
    private static float probeExposure = 1, probeRain, probeSnow;
    private static BlockPos lastProbe;
    private static boolean probeSnowMode;
    private static int probeAge;
    private static boolean lightIdentity;
    private static float flash, prevFlash;
    private static float lightMist,lightFlash,lightSnow;
    private static SkyPalette.Sample lightPalette;
    private static float lightPaletteStrength;
    public static void init() {
        WeatherOptions.init();
        WeatherShaders.init();
        AmbientScene.init();
        ClientPlayNetworking.registerGlobalReceiver(Atmosphere.SYNC, (client, handler, buf, sender) -> {
            float a = buf.readFloat(), b = buf.readFloat(), x = buf.readFloat(), z = buf.readFloat();
            boolean snow=buf.isReadable()&&buf.readBoolean();
            client.execute(() -> {
                if (client.getNetworkHandler() != handler) return;
                forcedSnow=snow;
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
            synced = forcedSnow = false; world = null; reset(); FogPass.release();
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
        visualsRunning=false; AmbientScene.reset(); WeatherAudio.reset(); WeatherGeometry.reset(); WeatherSky.reset(); flash = prevFlash = 0;
        exposure = prevExposure = probeExposure = 1;
        biomeRain = prevBiomeRain = probeRain = biomeSnow = prevBiomeSnow = probeSnow = 0;
        lastProbe=null;probeAge=0;
    }
    private static void tick(MinecraftClient c) {
        if (world != c.world) { reset(); world = c.world; rain = prevRain = targetRain; wet = prevWet = targetWet; }
        if (!active() || c.player == null) {if(visualsRunning)reset();else WeatherAudio.resetIfRunning();return;}
        boolean starting=!visualsRunning;
        visualsRunning=true;
        if(starting){rain=prevRain=targetRain;wet=prevWet=targetWet;wx=prevX=targetX;wz=prevZ=targetZ;}
        prevBiomeSnow=biomeSnow;prevBiomeRain=biomeRain;prevExposure=exposure;
        prevRain = rain; prevWet = wet; prevX = wx; prevZ = wz; prevFlash = flash;
        rain = WeatherModel.approach(rain, targetRain, .012f); wet = WeatherModel.approach(wet, targetWet, .004f);
        wx += (targetX - wx) * .15f; wz += (targetZ - wz) * .15f;
        if(rain<.055f) wx=wz=0;
        flash *= .79f;
        flash=Math.max(flash,WeatherGeometry.boltFlash());
        var camera=c.gameRenderer.getCamera();
        BlockPos pos=BlockPos.ofFloored(camera.getFocusedEntity()==null?c.player.getPos():camera.getPos());
        // Only probe loaded columns, once per five ticks in steady weather. Ease every tick,
        // but initialize immediately on join, weather activation or a large viewpoint jump.
        boolean relevant=Math.max(rain,targetRain)>.025f||Math.max(wet,targetWet)>.04f;
        if(relevant) {
            boolean jump=lastProbe==null||lastProbe.getSquaredDistance(pos)>16*16;
            if(jump||probeSnowMode!=forcedSnow||++probeAge>=5) {
                float e=0,nr=0,ns=0,total=0;
                for(int x=-4;x<=4;x+=4)for(int z=-4;z<=4;z+=4){
                    BlockPos sample=pos.add(x,0,z);
                    if(!c.world.isChunkLoaded(sample.getX()>>4,sample.getZ()>>4))continue;
                    total++;
                    if(c.world.isSkyVisible(sample))e++;
                    var type=Atmosphere.precipitation(c.world,sample,forcedSnow);
                    if(type==net.minecraft.world.biome.Biome.Precipitation.RAIN)nr++;
                    if(type==net.minecraft.world.biome.Biome.Precipitation.SNOW)ns++;
                }
                if(total>0){
                    probeExposure=e/total;probeRain=nr/total;probeSnow=ns/total;
                    lastProbe=pos;probeSnowMode=forcedSnow;probeAge=0;
                    if(jump){
                        exposure=prevExposure=probeExposure;biomeRain=prevBiomeRain=probeRain;biomeSnow=prevBiomeSnow=probeSnow;
                    }
                }else if(jump){
                    // A camera outside loaded chunks must not inherit rain or snow from its old biome.
                    lastProbe=null;probeRain=probeSnow=biomeRain=prevBiomeRain=biomeSnow=prevBiomeSnow=0;
                }
            }
            exposure+=(probeExposure-exposure)*.09712f;
            biomeRain+=(probeRain-biomeRain)*.08255f;
            biomeSnow+=(probeSnow-biomeSnow)*.08255f;
        }else lastProbe=null;
        AmbientScene.tick(c); WeatherSky.tick(); WeatherGeometry.tick(c); WeatherAudio.tick(c);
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
    public static float windX(float d) { return active()?MathHelper.lerp(d,prevX,wx):0; }
    public static float windZ(float d) { return active()?MathHelper.lerp(d,prevZ,wz):0; }
    public static float wind() { return active()?(float)Math.sqrt(wx*wx+wz*wz):0; }
    public static float exposure() { return exposure(1); }
    public static float exposure(float d) { return MathHelper.lerp(d,prevExposure,exposure); }
    public static boolean forcedSnow(){return forcedSnow;}
    public static float localRain() { return localRain(1); }
    public static float localRain(float d) { return rain(d)*MathHelper.lerp(d,prevBiomeRain,biomeRain); }
    public static float localSnow(float d){return rain(d)*MathHelper.lerp(d,prevBiomeSnow,biomeSnow);}
    public static float snowBlend(float d){return active()?MathHelper.lerp(d,prevBiomeSnow,biomeSnow):0;}
    public static float blizzard(float d){return WeatherModel.blizzard(rain(d))*snowBlend(d);}
    public static float localPrecipitation(){return Math.min(1,localRain()+localSnow(1));}
    public static float wetLocal(float d) { return wet(d)*MathHelper.lerp(d,prevBiomeRain,biomeRain); }
    public static float precipitationBiome() { return biomeRain; }
    public static float flash(float d) {
        return active() && !MinecraftClient.getInstance().options.getHideLightningFlashes().getValue() ? MathHelper.lerp(d,prevFlash,flash) : 0;
    }
    public static float mist(float d) { return rain(d)*Math.min(1,MathHelper.lerp(d,prevBiomeRain,biomeRain)+snowBlend(d)) * (.48f + .52f * exposure(d)); }
    public static Vec3d tint(Vec3d color, float d) {
        float r = mist(d), snow=localSnow(d),storm=blizzard(d);
        double grey = color.x*.24+color.y*.56+color.z*.20;
        Vec3d tinted=color;
        if(r>0) tinted=color.lerp(new Vec3d(grey*.88,grey*.97,grey*1.08),r*.38);
        tinted=tinted.lerp(new Vec3d(grey*.99,grey*1.04,grey*1.11),snow*.55);
        // Whiteout stays cold and desaturated, but never emits light in darkness.
        tinted=tinted.lerp(new Vec3d(grey*1.05,grey*1.09,grey*1.14),storm*exposure(d)*.38);
        float special=WeatherSky.paletteStrength(d);
        if(special>0) {
            var p=WeatherSky.palette(d);
            float warm=p.twilight()*(1-.82f*r)*special;
            // The existing scene luminance is retained (caves/underwater never turn brightly colored).
            Vec3d dawn=new Vec3d(grey*1.24,grey*.99,grey*.89);
            Vec3d dusk=new Vec3d(grey*1.35,grey*.78,grey*.75);
            tinted=tinted.lerp(dusk.lerp(dawn,p.dawn()),warm*.43);
            tinted=tinted.lerp(new Vec3d(grey*1.04,grey*.88,grey*1.31),p.violet()*.40*(1-snowBlend(d))*special);
        }
        return tinted.lerp(new Vec3d(.72,.80,.92),flash(d)*.26);
    }
    public static void prepareLightmap(float d) {
        lightMist=mist(d);lightFlash=flash(d);lightSnow=localSnow(d);
        lightPaletteStrength=active()?WeatherSky.paletteStrength(d):0;
        lightPalette=lightPaletteStrength>0?WeatherSky.palette(d):null;
        // No palette contribution or precipitation: preserve the original lightmap bytes.
        lightIdentity=lightMist==0&&lightSnow==0&&lightFlash==0&&
                (lightPalette==null||(lightPalette.twilight()==0&&lightPalette.violet()==0));
    }
    public static int lightColor(int abgr, int block, int sky) {
        float r=lightMist;
        boolean paletteEnabled=lightPalette!=null;
        if(lightIdentity||(r<=0&&!paletteEnabled&&lightFlash==0&&lightSnow==0)) return abgr;
        float skylight=sky/15f*(1-block/19f);
        float a=r*skylight*.13f, f=lightFlash*(sky/15f)*.43f;
        float rr=1-a,gg=1-a*.68f,bb=1-a*.35f;
        if(paletteEnabled) {
            var p=lightPalette;
            float w=p.twilight()*(1-.80f*r)*skylight*lightPaletteStrength;
            float purple=p.violet()*skylight*(1-lightSnow)*lightPaletteStrength;
            rr+=w*(.07f+.05f*(1-p.dawn()))+.028f*purple;
            gg-=w*.028f+purple*.045f;
            bb-=w*(.065f+.055f*(1-p.dawn()));bb+=purple*.045f;
        }
        rr-=lightSnow*skylight*.025f;bb+=lightSnow*skylight*.045f;
        int red = MathHelper.clamp((int)((abgr & 255)*rr+255*f),0,255);
        int green = MathHelper.clamp((int)(((abgr>>8)&255)*gg+255*f),0,255);
        int blue = MathHelper.clamp((int)(((abgr>>16)&255)*bb+255*f),0,255);
        return (abgr & 0xff000000) | blue<<16 | green<<8 | red;
    }
}
