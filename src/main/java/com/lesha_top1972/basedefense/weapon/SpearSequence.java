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
        new Beat(9,16,21,5,1.2,0)
    };
    private static final Beat DIAGONAL=new Beat(4,7,13,3,.6,36);
    public static int clip(int stage,boolean alternate){return stage+(alternate?SERIES.length:0);}
    public static boolean validClip(int id){return id>=0 && id<2*SERIES.length;}
    public static Beat beat(int id){
        if(!validClip(id))throw new IllegalArgumentException("Spear clip "+id);
        return id==clip(0,true)?DIAGONAL:SERIES[id%SERIES.length];
    }
    public static int next(int i,int age){return age>WINDOW?0:(i+1)%SERIES.length;}
    public static float damage(double distance){
        return distance<0 || distance>REACH?0:distance>=3?6.5f:5;
    }
}
