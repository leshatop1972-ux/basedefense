package com.lesha_top1972.basedefense.client.atmosphere;

/** Deterministic cosmetic schedule, based on the synchronized world day, never wall-clock time. */
public final class AmbientProfile {
    private AmbientProfile(){}
    public static float clamp(float a){return Math.max(0,Math.min(1,a));}
    public static float smooth(float a,float b,float x){float t=clamp((x-a)/(b-a));return t*t*(3-2*t);}
    private static long hash(long x){x^=x>>>30;x*=0xbf58476d1ce4e5b9L;x^=x>>>27;x*=0x94d049bb133111ebL;return x^(x>>>31);}
    public static boolean auroraNight(long day){return Math.floorMod(hash(day+46379),5)==0;}
    public static boolean anomalyNight(long day){return anomalyType(day)>0;}
    public static int anomalyType(long day){return Math.floorMod(hash(day+213189),13)==0?1:Math.floorMod(hash(day+683117),19)==0?2:0;}
    public static float night(long time){float t=Math.floorMod(time,24000L);return smooth(13000,14500,t)*(1-smooth(21300,23000,t));}
    public static float aurora(long time,float cold,float rain,float eternal){
        return auroraNight(Math.floorDiv(time,24000L))?night(time)*cold*(1-smooth(.05f,.52f,rain))*(1-eternal):0;
    }
    public static float anomaly(long time,float rain,float eternal){
        if(!anomalyNight(Math.floorDiv(time,24000L)))return 0;
        float t=Math.floorMod(time,24000L);
        return smooth(12500,14300,t)*(1-smooth(17800,19600,t))*(1-smooth(.1f,.75f,rain))*(1-eternal);
    }
    public static float room(float enclosure,float roof,float sky,float depth){
        return clamp(enclosure*roof*(1-smooth(.12f,.62f,sky))*(.60f+.40f*depth));
    }
    /** Leaves alone never turn a forest into a dusty underground room. */
    public static float dungeon(float solidWalls,float solidRoof,float sky,float depth,boolean belowSolidRoof){
        float shelter=Math.max(solidRoof,belowSolidRoof?.72f:0f);
        return Math.max(room(solidWalls,solidRoof,sky,depth),
                .38f*depth*shelter*(1-smooth(.10f,.60f,sky)));
    }
    public static float occlusion(float distance,float obstruction){
        return 1-.34f*smooth(2,9,distance)*clamp(obstruction);
    }
}
