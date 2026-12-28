package com.lesha_top1972.basedefense.weapon;

/** Both sides use the same contact times. Angles describe the horizontal fan in degrees. */
public final class BloodBladesSequence {
    private BloodBladesSequence(){}
    public static final int BUFFER=6, WINDOW=32;
    public static final float DAMAGE=4;
    public static final double REACH=3.25;
    // Distances in blocks, ordered from four ticks before contact to the last tick.
    public record Beat(int hit,int next,int length,int halfArc,boolean right,boolean left,
                       double load,double drive,double burst,double brake){
        public double step(int until){
            return switch(until){case 4->load;case 3->drive;case 2->burst;case 1->brake;default->0;};
        }
    }
    private static final Beat[] BEATS={
        new Beat(7,11,20,42,true,false,  .08,.31,.66,.27),
        new Beat(7,12,21,48,false,true,  .17,.34,.16,.05),
        new Beat(5,10,18,18,true,false,  .04,.51,.89,.34),
        new Beat(6,10,19,57,false,true,  .08,.14,.38,.13),
        new Beat(10,15,25,75,true,true,  .33,.58,.27,.08),
        new Beat(6,11,20,30,true,false,  .04,.08,.48,.29),
        new Beat(13,22,31,39,true,true,  .13,.69,.76,.24)
    };
    public static int count(){return BEATS.length;}
    public static boolean valid(int stage){return stage>=0 && stage<BEATS.length;}
    public static Beat beat(int stage){return BEATS[stage];}
    public static int next(int stage,int age){return age>WINDOW?0:(stage+1)%BEATS.length;}
    public static boolean finisher(int stage){return stage==BEATS.length-1;}
    public static boolean canBuffer(int stage,int age){
        int wait=beat(stage).next()-age;
        return wait>0 && wait<=BUFFER;
    }
}
