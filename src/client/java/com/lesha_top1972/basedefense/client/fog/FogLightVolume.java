package com.lesha_top1972.basedefense.client.fog;

import com.lesha_top1972.basedefense.client.weather.WeatherClient;
import com.lesha_top1972.basedefense.client.atmosphere.AmbientScene;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;

/**
 * Low-resolution world-aligned field of real block light, skylight and solid occupancy.
 * Sample only loaded columns. Three depth slices/tick, completed fields are uploaded atomically.
 * The shader interpolates the atlas in three dimensions; the values cannot clear the fog.
 */
final class FogLightVolume {
    static final int X=13,Y=9,Z=13,STEP=2;
    private static final int[] pending=new int[X*Y*Z],complete=new int[X*Y*Z];
    private static final BlockPos.Mutable probe=new BlockPos.Mutable();
    private static ClientWorld world;
    private static NativeImageBackedTexture texture;
    private static int slice=Z,wait,px,py,pz,ox,oy,oz;
    private static boolean ready,dirty;
    private static int maxLamp,scanLamp;
    private static boolean shafts;
    private static float lampFade,lampPrev,sunFade,sunPrev;
    private FogLightVolume(){}
    static void reset(){
        if(texture!=null){texture.close();texture=null;}
        world=null;slice=Z;wait=0;ready=dirty=false;maxLamp=0;shafts=false;lampFade=lampPrev=sunFade=sunPrev=0;
    }
    static void tick(MinecraftClient client,float event){
        if(WeatherClient.quality()==0||FogPass.program==null||client.world==null){
            if(world!=null)reset();
            return;
        }
        if(world!=client.world){reset();world=client.world;}
        boolean needed=AmbientScene.lightFieldNeeded(event);
        lampPrev=lampFade;sunPrev=sunFade;
        // Weather/room probes run less frequently than rendering. Fade instead of
        // switching the whole light pass on/off when a tree or chunk enters the cache.
        lampFade=approach(lampFade,needed&&ready&&maxLamp>=4?1:0);
        sunFade=approach(sunFade,needed&&ready&&shafts?1:0);
        if(!needed){
            if(lampFade==0&&sunFade==0&&lampPrev==0&&sunPrev==0&&(ready||slice!=Z))reset();
            return;
        }
        Vec3d cam=client.gameRenderer.getCamera().getPos();
        int cx=Math.floorDiv((int)Math.floor(cam.x),STEP)*STEP-X/2*STEP;
        int cy=Math.floorDiv((int)Math.floor(cam.y),STEP)*STEP-Y/2*STEP;
        int cz=Math.floorDiv((int)Math.floor(cam.z),STEP)*STEP-Z/2*STEP;
        // Drop stale data after teleportation instead of illuminating a different place.
        if(ready&&(Math.abs(cx-ox)>8||Math.abs(cy-oy)>6||Math.abs(cz-oz)>8)){ready=false;dirty=false;slice=Z;wait=0;lampFade=lampPrev=sunFade=sunPrev=0;}
        if(slice==Z){
            if(wait>0&&cx==ox&&cy==oy&&cz==oz){wait--;return;}
            px=cx;py=cy;pz=cz;slice=0;scanLamp=0;
        }
        int end=Math.min(Z,slice+3);
        for(;slice<end;slice++) for(int x=0;x<X;x++){
            int wx=px+x*STEP,wz=pz+slice*STEP;
            boolean loaded=world.isChunkLoaded(wx>>4,wz>>4);
            for(int y=0;y<Y;y++){
                int wy=py+y*STEP;
                int block=0,sky=0,opaque=255;
                if(loaded&&wy>=world.getBottomY()&&wy<world.getTopY()){
                    probe.set(wx,wy,wz);
                    block=world.getLightLevel(LightType.BLOCK,probe);
                    sky=world.getLightLevel(LightType.SKY,probe);
                    opaque=world.getBlockState(probe).isOpaqueFullCube(world,probe)?255:0;
                    scanLamp=Math.max(scanLamp,block);
                }
                pending[index(x,y,slice)]=0xff000000|(opaque<<16)|(sky*17<<8)|block*17;
            }
        }
        if(slice==Z){
            // The camera-relative origin is a uniform; only changed texels require a GL upload.
            if(!ready || !java.util.Arrays.equals(pending,complete)){
                System.arraycopy(pending,0,complete,0,complete.length);
                dirty=true;
            }
            ox=px;oy=py;oz=pz;maxLamp=scanLamp;
            shafts=hasShafts(complete);
            ready=true;wait=3;
        }
    }
    private static int index(int x,int y,int z){return (z*Y+y)*X+x;}
    /** GL upload is deferred until the render pass. Zero means no valid field. */
    static int upload(){
        if(!ready)return 0;
        if(texture==null){texture=new NativeImageBackedTexture(X,Y*Z,true);dirty=true;}
        if(dirty){
            var image=texture.getImage();
            if(image==null)return 0;
            for(int z=0;z<Z;z++)for(int y=0;y<Y;y++)for(int x=0;x<X;x++){
                image.setColor(x,z*Y+y,complete[index(x,y,z)]);
            }
            texture.upload();
            texture.setFilter(true,false);
            dirty=false;
        }
        return texture.getGlId();
    }
    private static float approach(float v,float target){return v<target?Math.min(target,v+.075f):Math.max(target,v-.075f);}
    private static int sky(int value){return (value>>>8)&255;}
    private static boolean air(int value){return ((value>>>16)&255)==0;}
    /** A direct-light opening with shade on both sides, not a generic open-air or canopy gradient. */
    static boolean hasShafts(int[] field){
        for(int z=1;z<Z-1;z++)for(int y=1;y<Y-1;y++)for(int x=1;x<X-1;x++){
            int cell=field[index(x,y,z)],above=field[index(x,y+1,z)];
            if(!air(cell)||sky(cell)<238||sky(above)<221||!air(above))continue;
            boolean xGap=sky(field[index(x-1,y,z)])<=170&&sky(field[index(x+1,y,z)])<=170;
            boolean zGap=sky(field[index(x,y,z-1)])<=170&&sky(field[index(x,y,z+1)])<=170;
            // A gap up to two cells wide can still be a distinct opening.
            boolean xWide=x>=2&&x<X-2&&sky(field[index(x-2,y,z)])<=170&&sky(field[index(x+2,y,z)])<=170;
            boolean zWide=z>=2&&z<Z-2&&sky(field[index(x,y,z-2)])<=170&&sky(field[index(x,y,z+2)])<=170;
            if(xGap||zGap||xWide||zWide)return true;
        }
        return false;
    }
    static float scattering(float d,float day){
        if(!ready)return 0;
        float l=lampPrev+(lampFade-lampPrev)*d;
        float s=sunPrev+(sunFade-sunPrev)*d;
        return Math.max(l,s*Math.max(0,Math.min(1,(day-.06f)/.28f)));
    }
    // Camera-relative subtraction in double precision also works at the world border.
    static float relativeX(double cameraX){return (float)(ox+.5-cameraX);}
    static float relativeY(double cameraY){return (float)(oy+.5-cameraY);}
    static float relativeZ(double cameraZ){return (float)(oz+.5-cameraZ);}
}
