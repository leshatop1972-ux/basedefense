package com.lesha_top1972.basedefense.skill;

import net.minecraft.util.math.Vec3d;

/** One clock for server contacts, animation accents and blade ignition. Times in ticks. */
public final class TestSequence {
    public static final int LENGTH = 177, COUNT = 5, STACKS = 7;
    public static final SkillTimeline TIMELINE = new SkillTimeline(LENGTH,48,62,74,104,147);
    public static final int BACK_A=30, BACK_B=80, BACK_C=113;
    public static final int REBRACE=launch(4)-7;
    private static final double[] ANGLE={-16,44,-43,0,31};
    private static final int[] TIMES={0,hit(0),hit(1),hit(2),hit(3),BACK_C,launch(4)-6,launch(4),hit(4),hit(4)+6,hit(4)+16,LENGTH};
    // Keep the thrust recovery and cutting speed independent of the longer wind-up and finish.
    private static final int[] KEY={0,32,41,49,69,75,81,83,86,90,92,102};

    public static double retreat(int tick,double distance,double halfWidth) {
        // A closing mob can eat the entire run-up during the hold. Leave a planted tick before launch.
        if(tick==REBRACE) return distance>=4.6+halfWidth?0:Math.min(2.8,5.4+halfWidth-distance);
        double gap=tick==BACK_C?5.4:tick==BACK_B?4.9:3.65;
        double limit=tick==BACK_C?4.2:tick==BACK_B?3.1:1.9;
        return Math.max(0,Math.min(limit,gap+halfWidth-distance));
    }
    public static int retreatTicks(int tick) { return tick==BACK_C?7:tick==REBRACE?6:5; }

    public static float poseTime(float tick) {
        int a=0;
        for(int i=0;i<TIMES.length-1;i++) {
            int b=TIMES[i+1];
            if(tick<=b) return KEY[i]+(KEY[i+1]-KEY[i])*(tick-a)/(b-a);
            a=b;
        }
        return KEY[KEY.length-1];
    }

    // Consume the remaining eased fraction toward the live flank, never snap to a fleeing target.
    public static Vec3d pursue(Vec3d from,Vec3d target,Vec3d axis,int stage,double radius,
                               int elapsed,int duration,double budget) {
        double before=progress(elapsed-1,duration);
        double fraction=(progress(elapsed,duration)-before)/Math.max(1e-8,1-before);
        double a=Math.toRadians(ANGLE[stage]),c=Math.cos(a),s=Math.sin(a);
        Vec3d goal=target.subtract(new Vec3d(axis.x*c+axis.z*s,0,axis.z*c-axis.x*s).multiply(radius));
        Vec3d step=new Vec3d(goal.x-from.x,0,goal.z-from.z).multiply(fraction);
        double cap=Math.max(0,Math.min(1.42,budget));
        return step.length()>cap ? step.normalize().multiply(cap) : step;
    }
    private static final int[] DAMAGE = {8,4,4,9,6};
    private TestSequence() {}
    /** Allow gravity and floor contact even when the supporting block disappears. */
    public static Vec3d grounded(Vec3d velocity) {
        if (velocity.y >= 0) return Vec3d.ZERO;
        return velocity.x == 0 && velocity.z == 0 ? velocity : new Vec3d(0, velocity.y, 0);
    }

    public static float swingPitch(int i) {
        return switch(i){case 1->1.26f;case 2->1.09f;case 4->.82f;default->1f;};
    }
    public static float impactPitch(int i) { return i==3?.76f:i==4?.82f:1.1f; }

    public static int hit(int i) { return TIMELINE.hit(i); }
    public static int launch(int i) { return hit(i) - (i == 1 || i == 2 ? 5 : 6); }

    /** Distance travelled by the end of a movement tick. Peak speed is in the middle. */
    public static double progress(int elapsed,int duration) {
        double u=Math.max(0,Math.min(1,(elapsed+1.0)/duration));
        return u*u*(3-2*u);
    }
    public static float multiplier(int inner, boolean full) {
        return 1 + .02f * Math.max(0, Math.min(25, inner)) + (full ? .25f : 0);
    }
    public static float playerDamage(float amount, java.util.UUID owner, java.util.UUID attacker) {
        return owner != null && attacker != null && !owner.equals(attacker) ? amount * .5f : amount;
    }

    public static float damage(int i, float scale) { return DAMAGE[i] * scale; }
}
