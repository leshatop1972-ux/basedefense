package com.lesha_top1972.basedefense.client.weather;

import com.lesha_top1972.basedefense.weather.WeatherSounds;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import java.util.ArrayList;
import java.util.List;

final class WeatherAudio {
    private static final SoundEvent[] EVENTS = {WeatherSounds.RAIN, WeatherSounds.DOWNPOUR, WeatherSounds.WIND,
            WeatherSounds.LEAVES, WeatherSounds.ROOF_WOOD, WeatherSounds.ROOF_METAL, WeatherSounds.SHELTER,
            WeatherSounds.SNOW,WeatherSounds.BLIZZARD,WeatherSounds.SNOW_DRIFT,WeatherSounds.SNOW_SHELTER};
    private static final Loop[] loops = new Loop[EVENTS.length];
    private static final List<Pending> pending = new ArrayList<>();
    private static float leaves, wood, metal, shelter;
    private static int roofTick, thunderCooldown, thunderDuck;
    private static final float[] targets=new float[EVENTS.length];
    private record Pending(Vec3d pos, int ticks, boolean distant) {}
    static void resetIfRunning(){if(!pending.isEmpty()||java.util.Arrays.stream(loops).anyMatch(java.util.Objects::nonNull))reset();}
    static void reset() {
        var manager = MinecraftClient.getInstance().getSoundManager();
        for (int i=0;i<loops.length;i++) {
            if (loops[i]!=null) manager.stop(loops[i]);
            loops[i]=null;
        }
        pending.clear(); leaves=wood=metal=shelter=0; roofTick=thunderCooldown=thunderDuck=0;
    }
    static void thunder(Vec3d pos, boolean distant) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || !WeatherClient.active() || pending.size() >= 12) return;
        double distance = pos.distanceTo(c.gameRenderer.getCamera().getPos());
        // The real-world distance is compressed to give readable echo across Minecraft's render distances.
        int delay = (int)Math.min(58, distance / 9.0);
        pending.add(new Pending(pos,delay,distant || distance > 135));
    }
    static void tick(MinecraftClient c) {
        if (c.options.getSoundVolume(SoundCategory.WEATHER)<=0) { if (java.util.Arrays.stream(loops).anyMatch(java.util.Objects::nonNull) || !pending.isEmpty()) reset(); return; }
        float r=WeatherClient.localRain(), snow=WeatherClient.localSnow(1), blizzard=WeatherClient.blizzard(1), e=WeatherClient.exposure(), w=WeatherClient.wind()*Math.max(0,Math.min(1,r*2));
        float precipitation=Math.min(1,r+snow);
        if(precipitation>.035f){if(roofTick++%8==0)scanRoof(c);}
        else {roofTick=0;leaves*=.92f;wood*=.92f;metal*=.92f;shelter*=.92f;}
        if(thunderCooldown>0) thunderCooldown--;
        if(thunderDuck>0) thunderDuck--;
        if(precipitation<.001f&&pending.isEmpty()) {
            boolean running=false;
            for(Loop loop:loops) if(loop!=null){running=true;break;}
            if(!running)return;
        }
        float heavy = Math.max(0,(r-.55f)/.45f);
        targets[0]=r*(.14f+.86f*r)*(.16f+.64f*e)*(1-.65f*heavy);
        targets[1]=heavy*(.10f+.65f*e);
        targets[2]=w*(.05f+.56f*e);
        targets[3]=r*leaves*(.15f+.60f*w);
        targets[4]=r*r*wood*.58f;
        targets[5]=r*r*metal*.55f;
        targets[6]=r*r*shelter*.46f;
        // Soft powder is almost silent in calm snow. A gale has its own low roar,
        // eddying grains, and a muffled layer that persists behind shelter.
        targets[7]=snow*(.14f+.28f*e)*(1-.72f*blizzard);
        targets[8]=blizzard*(.10f+.66f*e)*(.56f+.44f*WeatherClient.wind());
        targets[9]=snow*(.05f+.34f*blizzard)*e*(.28f+.72f*WeatherClient.wind());
        targets[10]=snow*(1-e)*(.20f+.36f*blizzard);
        var manager=c.getSoundManager();
        for (int i=0;i<loops.length;i++) {
            if (loops[i]==null || (!manager.isPlaying(loops[i]) && loops[i].age>5)) {
                loops[i]=null;
                if (targets[i]>.015f) { loops[i]=new Loop(EVENTS[i]); manager.play(loops[i]); }
            }
            if (loops[i]!=null) loops[i].target=targets[i]*.80f*(.90f-.25f*(i<7?heavy:blizzard))*(1-.48f*Math.min(1,thunderDuck/35f));
        }
        for (int i=pending.size()-1;i>=0;i--) {
            Pending p=pending.get(i);
            if (p.ticks>0) { pending.set(i,new Pending(p.pos,p.ticks-1,p.distant)); continue; }
            pending.remove(i);
            double distance=p.pos.distanceTo(c.gameRenderer.getCamera().getPos());
            if (distance>340 || thunderCooldown>0) continue;
            thunderCooldown=145; thunderDuck=125;
            float volume=(float)(1.24-Math.min(.36,distance/750)) * (.68f+.32f*e);
            Vec3d ear=c.gameRenderer.getCamera().getPos(), dir=p.pos.subtract(ear).normalize();
            // Spatial source compressed to 4–8 blocks; natural distance attenuation is set above.
            Vec3d source=ear.add(dir.multiply(Math.min(8,distance*.08)));
            SoundEvent event=p.distant?WeatherSounds.THUNDER_DISTANT:WeatherSounds.THUNDER;
            manager.play(new PositionedSoundInstance(event,SoundCategory.WEATHER,volume,.94f+c.world.random.nextFloat()*.12f,
                    net.minecraft.util.math.random.Random.create(),source.x,source.y,source.z));
        }
    }
    private static void scanRoof(MinecraftClient c) {
        BlockPos center=BlockPos.ofFloored(c.gameRenderer.getCamera().getPos());
        float l=0,w=0,m=0,s=0;
        for(int x=-3;x<=3;x+=3) for(int z=-3;z<=3;z+=3) {
            BlockPos sample=center.add(x,0,z);
            if (!c.world.isChunkLoaded(sample.getX()>>4,sample.getZ()>>4)) continue;
            int roofY=c.world.getTopY(Heightmap.Type.MOTION_BLOCKING,sample.getX(),sample.getZ())-1;
            for(int yy=center.getY(); yy<=Math.min(roofY,center.getY()+14); yy++) {
                BlockState state=c.world.getBlockState(new BlockPos(sample.getX(),yy,sample.getZ()));
                if (state.isAir() || state.getCollisionShape(c.world,new BlockPos(sample.getX(),yy,sample.getZ())).isEmpty()) continue;
                if (state.isIn(BlockTags.LEAVES)) l+=1f/9;
                else if (state.getSoundGroup()==BlockSoundGroup.WOOD || state.isIn(BlockTags.PLANKS) || state.isIn(BlockTags.LOGS)) w+=1f/9;
                else if (state.getSoundGroup()==BlockSoundGroup.METAL || state.getSoundGroup()==BlockSoundGroup.COPPER || state.getSoundGroup()==BlockSoundGroup.NETHERITE || state.getSoundGroup()==BlockSoundGroup.CHAIN) m+=1f/9;
                else s+=1f/9;
                break;
            }
            if (roofY>center.getY()+14) s+=1f/9;
            // Nearby foliage is measured; the audio gain is zero without precipitation.
            if (c.world.getBlockState(new BlockPos(sample.getX(),roofY,sample.getZ())).isIn(BlockTags.LEAVES)) l+=.04f;
        }
        leaves+=(Math.min(1,l)-leaves)*.33f; wood+=(Math.min(1,w)-wood)*.33f;
        metal+=(Math.min(1,m)-metal)*.33f; shelter+=(Math.min(1,s)-shelter)*.33f;
    }
    private static final class Loop extends MovingSoundInstance {
        float target; int age;
        Loop(SoundEvent event) {
            super(event,SoundCategory.WEATHER,net.minecraft.util.math.random.Random.create());
            repeat=true; repeatDelay=0; relative=true; attenuationType=SoundInstance.AttenuationType.NONE;
            volume=.001f; pitch=1;
        }
        @Override public void tick() {
            age++; volume=Math.max(.001f,volume+(target-volume)*.075f);
            if(target<.004f && volume<.006f && age>60) setDone();
        }
    }
}
