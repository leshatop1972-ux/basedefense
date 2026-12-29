package com.lesha_top1972.basedefense.skill;

import net.minecraft.util.math.Vec3d;

public final class SeveranceSequence {
    private SeveranceSequence() {}
    public static final int FIRST=16, INTERVAL=6, COUNT=5, WINDOW=INTERVAL*COUNT;
    public static final int RETURN=FIRST+1+WINDOW, RELEASE=RETURN+1+WINDOW, LENGTH=RELEASE+7;
    public static final int RIFT_LENGTH=66, RIFT_PASS=FIRST+1, RIFT_HIT=RIFT_PASS+29;
    public static final SkillTimeline RIFT=new SkillTimeline(RIFT_LENGTH,RIFT_HIT);
    public static final float RIFT_DAMAGE=30;
    public static final float DAMAGE=3;
    public static final double MAX_PASS=9.5;

    public record Pass(Vec3d axis,Vec3d step) {}

    // The landing point is fixed only for the duration of this server tick.
    // Near-coincident centres are possible when the enemy runs into the draw.
    public static Pass plan(Vec3d from,Vec3d foe,double width,Vec3d fallback) {
        Vec3d delta=new Vec3d(foe.x-from.x,0,foe.z-from.z);
        double distance=delta.length();
        if (distance>7 || Math.abs(from.y-foe.y)>1.6) return null;
        Vec3d dir=distance<.08?fallback.normalize():delta.normalize();
        double length=distance+1.65+width*.72;
        if (dir.lengthSquared()<.5 || length>MAX_PASS) return null;
        return new Pass(dir,dir.multiply(length));
    }

    public static boolean crosses(int tick) {
        return tick==TIMELINE.hit(0) || tick==TIMELINE.hit(COUNT);
    }

    public static final SkillTimeline TIMELINE=new SkillTimeline(LENGTH,
            java.util.stream.IntStream.range(0,COUNT*2)
                    .map(i->(i<COUNT?FIRST:RETURN)+1+i%COUNT*INTERVAL).toArray());
}
