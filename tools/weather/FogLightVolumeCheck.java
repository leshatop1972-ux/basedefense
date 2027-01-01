package com.lesha_top1972.basedefense.client.fog;

/** Regression: the CPU render gate agrees with the visual distinction between a
 * narrow lit gap and common skylight gradients in open air/forest/coast. */
public final class FogLightVolumeCheck {
    private static int[] field(java.util.function.IntBinaryOperator level){
        int[] field=new int[FogLightVolume.X*FogLightVolume.Y*FogLightVolume.Z];
        for(int z=0;z<FogLightVolume.Z;z++)for(int y=0;y<FogLightVolume.Y;y++)for(int x=0;x<FogLightVolume.X;x++)
            field[(z*FogLightVolume.Y+y)*FogLightVolume.X+x]=0xff000000|(level.applyAsInt(x,y)*17<<8);
        return field;
    }
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        check(!FogLightVolume.hasShafts(field((x,y)->15)),"uniform skylight");
        check(!FogLightVolume.hasShafts(field((x,y)->y<4?10:15)),"canopy gradient");
        check(!FogLightVolume.hasShafts(field((x,y)->Math.min(15,9+Math.max(0,x-4)*3))),"one-sided coast");
        check(FogLightVolume.hasShafts(field((x,y)->x==5||x==6?15:6)),"narrow sunlit opening");
        System.out.println("Fog render gate: clear forest/coast excluded; a real shaft retained.");
    }
}
