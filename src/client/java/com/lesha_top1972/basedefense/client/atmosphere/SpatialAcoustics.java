package com.lesha_top1972.basedefense.client.atmosphere;

import com.lesha_top1972.basedefense.client.weather.WeatherClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.*;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.random.Random;
import java.util.ArrayList;
import java.util.WeakHashMap;

/** Conservative direct-sound occlusion and bounded early reflections, no OpenAL extension required. */
public final class SpatialAcoustics {
    private static final WeakHashMap<SoundInstance,Sample> CACHE=new WeakHashMap<>();
    private static final ArrayList<Reflection> PENDING=new ArrayList<>();
    private static float target,reverb,size;
    private static Vec3d wall=Vec3d.ZERO;
    private static int budget=4,lastEcho=-1000;
    private record Sample(int tick,float gain,Vec3d source,Vec3d ear){}
    private record Reflection(int due,Echo sound){}
    private SpatialAcoustics(){}
    static void room(float walls,float roof,float distance,Vec3d point,float hardness){
        target=AmbientProfile.clamp(walls*roof*(.35f+.65f*AmbientProfile.smooth(2,11,distance))*(.32f+.68f*hardness));
        size=distance;wall=point;
    }
    static void reset(){CACHE.clear();PENDING.clear();reverb=target=size=0;lastEcho=-1000;AmbientAudio.reset();}
    static void tick(MinecraftClient c){
        budget=WeatherClient.quality()==0?2:5;
        reverb+=(target-reverb)*.13f;
        int now=AmbientScene.tickCount();
        for(int i=PENDING.size()-1;i>=0;i--){
            Reflection p=PENDING.get(i);
            if(p.due<=now){PENDING.remove(i);if(reverb>.13f)c.getSoundManager().play(p.sound);}
        }
        if(CACHE.size()>192)CACHE.clear();
        AmbientAudio.tick(c);
    }
    private static boolean eligible(SoundInstance s){
        if(s instanceof Echo||s.isRelative()||s.getAttenuationType()==SoundInstance.AttenuationType.NONE)return false;
        // Never alter custom combat telegraphs or music, voice, weather, records, UI.
        if(!s.getId().getNamespace().equals("minecraft"))return false;
        return s.getCategory()==SoundCategory.BLOCKS||s.getCategory()==SoundCategory.PLAYERS||
                s.getCategory()==SoundCategory.NEUTRAL||s.getCategory()==SoundCategory.HOSTILE||s.getCategory()==SoundCategory.AMBIENT;
    }
    public static float gain(SoundInstance s){
        MinecraftClient c=MinecraftClient.getInstance();
        if(!WeatherClient.active()||c.player==null||!c.isOnThread()||!eligible(s))return 1;
        Vec3d ear=c.gameRenderer.getCamera().getPos(),p=new Vec3d(s.getX(),s.getY(),s.getZ());
        double distance=ear.distanceTo(p);
        if(distance<3||distance>40)return 1;
        int now=AmbientScene.tickCount();
        Sample prev=CACHE.get(s);
        if(prev!=null&&now-prev.tick<10&&p.squaredDistanceTo(prev.source)<4&&ear.squaredDistanceTo(prev.ear)<4)return prev.gain;
        if(budget<=0)return prev==null?1:prev.gain;
        budget--;
        var hit=AmbientScene.cast(c,ear,p);
        float blocked=hit!=null&&hit.getType()!=HitResult.Type.MISS&&hit.getPos().distanceTo(p)>1.25?.85f:0;
        // A second ray above the listener makes edges less abrupt if we have budget left.
        if(blocked>0&&budget>0){budget--;var alt=AmbientScene.cast(c,ear.add(0,.55,0),p.add(0,.25,0));
            if(alt==null||alt.getType()==HitResult.Type.MISS||alt.getPos().distanceTo(p)<1.25)blocked=.30f;}
        float g=AmbientProfile.occlusion((float)distance,blocked);
        if(s.getCategory()==SoundCategory.HOSTILE||s.getCategory()==SoundCategory.PLAYERS)g=Math.max(.84f,g);
        if(prev!=null)g=(prev.gain+g)*.5f;
        CACHE.put(s,new Sample(now,g,p,ear));return g;
    }
    public static void played(SoundInstance s){
        MinecraftClient c=MinecraftClient.getInstance();
        if(!WeatherClient.active()||c.player==null||!c.isOnThread()||!eligible(s)||s.isRepeatable()||reverb<.20f||
                PENDING.size()>5||s.getSound()==null||s.getSound()==SoundManager.MISSING_SOUND)return;
        // Reflections of footsteps, digging, doors and blocks, not creature warnings or combat hits.
        String id=s.getId().getPath();
        if(!(s.getCategory()==SoundCategory.BLOCKS||s.getCategory()==SoundCategory.PLAYERS&&id.endsWith(".step")))return;
        if(id.contains("attack")||id.contains("explode")||id.contains("hurt")||id.contains("anvil"))return;
        Vec3d ear=c.gameRenderer.getCamera().getPos(),src=new Vec3d(s.getX(),s.getY(),s.getZ());
        if(src.distanceTo(ear)>12)return;
        int now=AmbientScene.tickCount();
        if(now-lastEcho<3)return;
        lastEcho=now;
        Vec3d reflected=wall.lerp(ear,.55);
        float gain=Math.min(.18f,Math.max(0,s.getVolume())*reverb*.20f);
        if(gain<.025)return;
        int delay=Math.max(2,Math.min(6,(int)(size*.55f)));
        PENDING.add(new Reflection(now+delay,new Echo(s,reflected,gain,.96f)));
        if(reverb>.65f&&PENDING.size()<5)PENDING.add(new Reflection(now+delay+3,new Echo(s,reflected.lerp(ear,.30),gain*.42f,.92f)));
    }
    private static final class Echo extends PositionedSoundInstance {
        private final Sound original;
        Echo(SoundInstance s,Vec3d position,float volume,float pitch){
            super(s.getId(),s.getCategory(),volume,Math.max(.5f,s.getPitch()*pitch),Random.create(),false,0,AttenuationType.LINEAR,position.x,position.y,position.z,false);
            original=s.getSound();
        }
        @Override public WeightedSoundSet getSoundSet(SoundManager manager){
            // Exact selected asset, no second subtitle and no recursive echo.
            sound=original;return new WeightedSoundSet(getId(),null);
        }
    }
}
