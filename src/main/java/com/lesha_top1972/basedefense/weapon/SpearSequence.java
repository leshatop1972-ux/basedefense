package com.lesha_top1972.basedefense.weapon;

/** Common contact clock. Distances are blocks, times are server ticks. */
public final class SpearSequence {
    private SpearSequence() {}
    public static final double REACH=4.5;
    public static final int WINDOW=22, BUFFER=4;
    public record Beat(int hit,int next,int length,int steps,double travel,int halfArc) {
        public double step(int age) {
            int i=age-(hit-steps);
            if(i<0 || i>=steps)return 0;
            return travel*(ease((i+1.0)/steps)-ease((double)i/steps));
        }
        // Sample live input on every step. Skipped distance is never paid back later.
        public double forwardStep(int age,float forward,float sideways){
            return forward>0 && sideways==0?step(age):0;
        }
        private static double ease(double u){return u*u*(3-2*u);}
    }
    private static final Beat[] SERIES={
        new Beat(4,7,13,3,.6,0),
        new Beat(5,8,14,0,0,90),
        new Beat(9,16,21,5,1.2,0),
        new Beat(7,12,19,0,0,66),
        new Beat(11,19,26,5,1.1,0)
    };
    private static final Beat DIAGONAL=new Beat(4,7,13,3,.6,36);
    // Keep the original six animation IDs. The last two beats have their own
    // paired clips but share the same input windows and contact markers.
    public static final int COUNT=SERIES.length;
    public static int clip(int stage,boolean alternate){
        return stage<3?stage+(alternate?3:0):stage+3+(alternate?2:0);
    }
    public static int index(int id){return id<6?id%3:3+(id-6)%2;}
    public static boolean finisher(int id){return index(id)==COUNT-1;}
    public static boolean validClip(int id){return id>=0 && id<2*SERIES.length;}
    public static Beat beat(int id){
        if(!validClip(id))throw new IllegalArgumentException("Spear clip "+id);
        return id==clip(0,true)?DIAGONAL:SERIES[index(id)];
    }
    public static int next(int i,int age){return age>WINDOW?0:(i+1)%SERIES.length;}
    public static boolean tipRange(double distance){
        return distance>=3 && distance<=REACH;
    }
    public static float damage(double distance){
        if(!Double.isFinite(distance) || distance<0 || distance>REACH)return 0;
        return tipRange(distance)?9:5;
    }
}
