package com.lesha_top1972.basedefense.skill;

import net.minecraft.util.math.Vec3d;

/** Times in server ticks. A spear is a single contact even when it crosses multiple bodies. */
public final class CrimsonScore {
    private CrimsonScore(){}
    public static final int RELEASE=43, RECOVERY=60, COUNT=8, DAMAGE=6;
    public static final SkillTimeline FEAST=new SkillTimeline(106,10,20,31,46,58,68,88);
    private static final int[] CUT={2,3,0,4,1,5,6};
    private static final int[] START={0,14,24,36,51,62,75};
    public static int cut(int i){return CUT[i];}
    public static int start(int i){return START[i];}
    public static int index(float age){
        int i=0;
        while(i+1<START.length && age>=START[i+1])i++;
        return i;
    }
    public static boolean raises(int i){return i==3 || i==5;}
    public static int units(int i){return (i&1)==0?3:0;}
    public static double advance(int i,int left,double gap){
        if(left<1 || left>8)return 0;
        double load=i==6?3.45:i==3?2.75:2.32;
        return left>4?Math.min(0,Math.max(i==6?-.48:-.24,gap-load)):
                Math.min(i==0?1.42:.91,Math.max(0,gap-1.57)*switch(left){case 4->.15;case 3->.5;default->1;});
    }
    public static int form(int i){return 5+i*3;}
    public static int recipient(int spear,int enemies){return spear%enemies;}
    public static int flight(double blocks){return Math.max(4,(int)Math.ceil(blocks/1.72));}
    public static Vec3d crown(Vec3d root,int i){
        double a=i*Math.PI/4+.392699;
        return root.add(1.96*Math.cos(a),2.81+.22*Math.cos(2*a),1.96*Math.sin(a));
    }
    public static Vec3d path(Vec3d from,Vec3d to,double u){
        return from.lerp(to,u).add(0,1.35*u*(1-u),0);
    }
}
