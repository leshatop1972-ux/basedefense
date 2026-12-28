package com.lesha_top1972.basedefense.weapon;

/** Both sides use the same contact times. Angles describe the horizontal fan in degrees. */
public final class BloodBladesSequence {
    private BloodBladesSequence(){}
    public static final int BUFFER=6, WINDOW=32;
    public static final float DAMAGE=4;
    public static final double REACH=3.25;
    public record Beat(int hit,int next,int length,int halfArc){}
    private static final Beat[] BEATS={
        new Beat(7,11,20,42),
        new Beat(7,11,21,48),
        new Beat(10,16,25,75),
        new Beat(13,22,31,39)
    };
    public static boolean valid(int stage){return stage>=0 && stage<BEATS.length;}
    public static Beat beat(int stage){return BEATS[stage];}
    public static int next(int stage,int age){return age>WINDOW?0:(stage+1)%BEATS.length;}
    public static boolean finisher(int stage){return stage==BEATS.length-1;}
    public static boolean canBuffer(int stage,int age){
        int wait=beat(stage).next()-age;
        return wait>0 && wait<=BUFFER;
    }
}
