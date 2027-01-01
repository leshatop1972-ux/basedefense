package com.lesha_top1972.basedefense.client.atmosphere;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos;
import net.minecraft.client.render.CameraSubmersionType;
import java.util.Random;

/** Low-level cave air and abnormal silence; isolated spatial drip cues, never a music bed. */
final class AmbientAudio {
    private static final SoundEvent CAVE=SoundEvent.of(new Identifier("basedefense","ambient.cave_air"));
    private static final SoundEvent ANOMALY=SoundEvent.of(new Identifier("basedefense","ambient.anomaly"));
    private static final Loop[] loops=new Loop[2];
    private static final Random RNG=new Random(371829L);
    private static int next=160;
    static void reset(){
        var m=MinecraftClient.getInstance().getSoundManager();
        for(int i=0;i<loops.length;i++){if(loops[i]!=null)m.stop(loops[i]);loops[i]=null;}
        next=160;
    }
    static void tick(MinecraftClient c){
        if(c.options.getSoundVolume(SoundCategory.AMBIENT)<=0){if(loops[0]!=null||loops[1]!=null)reset();return;}
        boolean dry=c.gameRenderer.getCamera().getSubmersionType()==CameraSubmersionType.NONE;
        float cave=dry?AmbientScene.dungeon(1):0,anomaly=dry?AmbientScene.anomaly(1)*(1-AmbientScene.roof()*.72f):0;

        var manager=c.getSoundManager();
        for(int i=0;i<2;i++){
            float target=i==0?cave*.23f:anomaly*(.17f-.10f*AmbientScene.anomalyKind());
            if(loops[i]==null||!manager.isPlaying(loops[i])&&loops[i].age>5){loops[i]=null;if(target>.014f){loops[i]=new Loop(i==0?CAVE:ANOMALY);manager.play(loops[i]);}}
            if(loops[i]!=null)loops[i].target=target;
        }
        if(cave>.50f&&--next<=0){
            next=130+RNG.nextInt(260);
            Vec3d cam=c.gameRenderer.getCamera().getPos();
            Vec3d p=cam.add((RNG.nextDouble()-.5)*16,1.0,(RNG.nextDouble()-.5)*16);
            BlockPos b=BlockPos.ofFloored(p);
            if(AmbientScene.loaded(c,b)&&c.world.getBlockState(b).isAir()){
                var hit=AmbientScene.cast(c,p,p.add(0,7,0));
                if(hit!=null&&hit.getType()==net.minecraft.util.hit.HitResult.Type.BLOCK)
                    manager.play(new PositionedSoundInstance(SoundEvents.BLOCK_POINTED_DRIPSTONE_DRIP_WATER,SoundCategory.AMBIENT,.18f+RNG.nextFloat()*.12f,.76f+RNG.nextFloat()*.42f,net.minecraft.util.math.random.Random.create(),p.x,p.y,p.z));
            }
        }
    }
    private static final class Loop extends MovingSoundInstance {
        float target;int age;
        Loop(SoundEvent event){
            super(event,SoundCategory.AMBIENT,net.minecraft.util.math.random.Random.create());
            repeat=true;repeatDelay=0;relative=true;attenuationType=AttenuationType.NONE;volume=.001f;pitch=1;
        }
        @Override public void tick(){
            age++;volume=Math.max(.001f,volume+(target-volume)*.045f);
            if(age>70&&target<.003f&&volume<.005f)setDone();
        }
    }
}
