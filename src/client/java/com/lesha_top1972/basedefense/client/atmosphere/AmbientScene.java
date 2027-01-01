package com.lesha_top1972.basedefense.client.atmosphere;

import com.lesha_top1972.basedefense.client.weather.WeatherClient;
import com.lesha_top1972.basedefense.client.fog.FogVisuals;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.render.CameraSubmersionType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.LightType;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.biome.Biome;
import net.minecraft.util.hit.HitResult;
import net.minecraft.text.Text;
import java.util.Random;

/** One cached environment probe drives lights, weather phenomena, cave particles and room acoustics. */
public final class AmbientScene {
    private static final Vec3d[] DIRECTIONS={
        new Vec3d(1,0,0),new Vec3d(-1,0,0),new Vec3d(0,0,1),new Vec3d(0,0,-1),
        new Vec3d(1,.28,1).normalize(),new Vec3d(1,.28,-1).normalize(),new Vec3d(-1,.28,1).normalize(),new Vec3d(-1,.28,-1).normalize(),
        new Vec3d(0,1,0),new Vec3d(.35,1,.4).normalize(),new Vec3d(-.4,1,-.35).normalize()};
    private static final Random RNG=new Random(381391L);
    private static ClientWorld world;
    private static int tick,preview; // 0 auto, 1 aurora, 2 quiet, 3 dungeon, 4 shimmer
    private static float cold,roof,sky,room,roomPrev,roomTarget,aurora,auroraPrev,anomaly,anomalyPrev,reflectDist=7;
    private static float lamp,anomalyKind;
    private static boolean lightEdge;
    private static Vec3d echoPoint=Vec3d.ZERO;
    private AmbientScene(){}
    public static void init(){
        ClientCommandRegistrationCallback.EVENT.register((dispatcher,registry)->{
            var b=literal("bdatmosphere").requires(s->MinecraftClient.getInstance().isInSingleplayer());
            String[] modes={"auto","aurora","anomaly","dungeon","shimmer"};
            for(int i=0;i<modes.length;i++){int mode=i;String name=modes[i];
                b.then(literal(name).executes(ctx->{preview=mode;ctx.getSource().sendFeedback(Text.literal("Атмосфера: "+switch(mode){case 1->"северное сияние";case 2->"аномальная тишина";case 3->"подземелье";case 4->"перламутровое свечение";default->"автоматически";}));return 1;}));}
            dispatcher.register(b);
        });
    }
    public static void reset(){
        world=null;tick=0;preview=0;room=roomPrev=roomTarget=aurora=auroraPrev=anomaly=anomalyPrev=cold=roof=0;
        sky=1;lamp=anomalyKind=0;lightEdge=false;reflectDist=7;echoPoint=Vec3d.ZERO;SpatialAcoustics.reset();
    }
    public static void tick(MinecraftClient c){
        if(!WeatherClient.active()||c.player==null){
            if(world!=null)reset();return;
        }
        if(world!=c.world){reset();world=c.world;}
        tick++;
        roomPrev=room;auroraPrev=aurora;anomalyPrev=anomaly;
        if(tick%10==1)probe(c);
        float f=FogVisuals.fog(1);
        long time=c.world.getTimeOfDay();
        float at=AmbientProfile.aurora(time,cold,WeatherClient.rain(1),f);
        float nt=AmbientProfile.anomaly(time,WeatherClient.rain(1),f);
        if(preview==1){at=(1-f)*(1-WeatherClient.rain(1));nt=0;}
        if(preview==2||preview==4){nt=1-f;at=0;}
        int kind=preview==4?2:preview==2?1:AmbientProfile.anomalyType(Math.floorDiv(time,24000L));
        if(nt>.01f)anomalyKind+=(kind==2?1-anomalyKind:-anomalyKind)*.04f;
        if(nt>.01f)at*=1-nt;
        aurora+=(at-aurora)*.035f;anomaly+=(nt-anomaly)*.025f;
        room+=(Math.max(roomTarget,preview==3?.85f:0)-room)*.075f;
        SpatialAcoustics.tick(c);
        if(c.gameRenderer.getCamera().getSubmersionType()!=CameraSubmersionType.NONE||c.options.getParticles().getValue()==net.minecraft.client.option.ParticlesMode.MINIMAL)return;
        // Very sparse vanilla motes: not a screen overlay or a new type of ore/block.
        if(room>.35f&&tick%((WeatherClient.quality()==2)?5:9)==0&&RNG.nextFloat()<room*.75f)
            mote(c,false);
        if(anomaly>.5f&&roof<.45f&&tick%20==0&&RNG.nextFloat()<.40f)mote(c,true);
    }
    private static void probe(MinecraftClient c){
        Vec3d cam=c.gameRenderer.getCamera().getPos();
        BlockPos at=BlockPos.ofFloored(cam);
        if(!loaded(c,at)){roomTarget=0;cold=0;roof=0;sky=1;lamp=0;lightEdge=false;SpatialAcoustics.room(0,0,7,cam,0);return;}
        sky=c.world.getLightLevel(LightType.SKY,at)/15f;
        int low=15,high=0;
        for(int x=-5;x<=5;x+=5)for(int z=-5;z<=5;z+=5){
            BlockPos p=at.add(x,0,z);if(!loaded(c,p))continue;
            int value=c.world.getLightLevel(LightType.SKY,p);low=Math.min(low,value);high=Math.max(high,value);
        }
        lightEdge=low<12&&high>7;
        lamp=c.world.getLightLevel(LightType.BLOCK,at)/15f;
        cold=c.world.getBiome(at).value().getPrecipitation(at)==Biome.Precipitation.SNOW?1:0;
        float walls=0,ceil=0,solidWalls=0,solidCeil=0,total=0,hardness=0;Vec3d best=cam;double bestDist=0;
        for(int i=0;i<DIRECTIONS.length;i++){
            Vec3d end=cam.add(DIRECTIONS[i].multiply(14));
            var hit=cast(c,cam,end);
            if(hit==null||hit.getType()==HitResult.Type.MISS)continue;
            double distance=cam.distanceTo(hit.getPos());
            var state=c.world.getBlockState(hit.getBlockPos());
            boolean foliage=state.isIn(BlockTags.LEAVES);
            if(i<8){walls++;if(!foliage)solidWalls++;total+=(float)distance;
                var group=state.getSoundGroup();
                hardness+=group==BlockSoundGroup.WOOL||group==BlockSoundGroup.GRASS||group==BlockSoundGroup.AZALEA_LEAVES||group==BlockSoundGroup.CHERRY_LEAVES?.26f:
                        group==BlockSoundGroup.WOOD?.54f:group==BlockSoundGroup.METAL||group==BlockSoundGroup.GLASS?.98f:.84f;
                if(distance>bestDist){bestDist=distance;best=hit.getPos().lerp(cam,.12);}}
            else {ceil++;if(!foliage)solidCeil++;}
        }
        roof=ceil/3f;
        reflectDist=walls>0?total/walls:7;
        echoPoint=best;
        float depth=AmbientProfile.clamp((64-at.getY())/48f);
        boolean belowSolidRoof=solidCeil>0;
        // Tall caverns may have no ceiling inside the 14-block probe. Only in
        // dark, low terrain check farther up the already loaded vertical column;
        // do not rebuild a client heightmap or treat a canopy as rock.
        if(!belowSolidRoof&&depth>.01f&&sky<.60f){
            double reach=Math.min(128,c.world.getTopY()-cam.y);
            if(reach>14){
                var upper=c.world.raycast(new RaycastContext(cam,cam.add(0,reach,0),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,c.player));
                belowSolidRoof=upper.getType()==HitResult.Type.BLOCK&&!c.world.getBlockState(upper.getBlockPos()).isIn(BlockTags.LEAVES);
            }
        }
        roomTarget=AmbientProfile.dungeon(solidWalls/8f,solidCeil/3f,sky,depth,belowSolidRoof);
        // Lit or large man-made rooms retain quieter reflection without pretending to be deep caves.
        SpatialAcoustics.room(walls/8f,roof,reflectDist,echoPoint,walls>0?hardness/walls:0);
    }
    static boolean loaded(MinecraftClient c,BlockPos p){return c.world!=null&&c.world.isChunkLoaded(p.getX()>>4,p.getZ()>>4);}
    static net.minecraft.util.hit.BlockHitResult cast(MinecraftClient c,Vec3d a,Vec3d b){
        if(c.world==null||c.player==null)return null;
        int n=Math.max(1,(int)Math.ceil(a.distanceTo(b)/2));
        for(int i=0;i<=n;i++)if(!loaded(c,BlockPos.ofFloored(a.lerp(b,i/(double)n))))return null;
        return c.world.raycast(new RaycastContext(a,b,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,c.player));
    }
    private static void mote(MinecraftClient c,boolean anom){
        Vec3d cam=c.gameRenderer.getCamera().getPos();
        Vec3d p=cam.add((RNG.nextDouble()-.5)*12,(RNG.nextDouble()-.5)*5,(RNG.nextDouble()-.5)*12);
        BlockPos b=BlockPos.ofFloored(p);
        if(!loaded(c,b)||!c.world.getBlockState(b).isAir()||(!anom&&c.world.getLightLevel(LightType.BLOCK,b)<3))return;
        c.world.addParticle(anom?ParticleTypes.GLOW:ParticleTypes.WHITE_ASH,p.x,p.y,p.z,0,.002,0);
    }
    public static float aurora(float d){return MathHelper.lerp(d,auroraPrev,aurora);}
    public static float anomaly(float d){return MathHelper.lerp(d,anomalyPrev,anomaly);}
    public static float anomalyKind(){return anomalyKind;}
    public static float dungeon(float d){return MathHelper.lerp(d,roomPrev,room);}
    public static float roof(){return roof;}
    public static float sky(){return sky;}
    public static float lamp(){return lamp;}
    public static int tickCount(){return tick;}
    public static boolean lightFieldNeeded(float event){
        return event>.012f||WeatherClient.active()&&(lightEdge||roof>.08f||sky<.95f||lamp>.05f||dungeon(1)>.02f||WeatherClient.rain(1)>.15f||world!=null&&AmbientProfile.night(world.getTimeOfDay())>.1f);
    }
}
