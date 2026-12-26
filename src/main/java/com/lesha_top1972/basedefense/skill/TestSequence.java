package com.lesha_top1972.basedefense.skill;

import net.minecraft.util.math.Vec3d;

/** One clock for server contacts, animation accents and blade ignition. Times in ticks. */
public final class TestSequence {
    public static final int LENGTH = 102, COUNT = 5, STACKS = 7;
    public static final SkillTimeline TIMELINE = new SkillTimeline(LENGTH,32,41,49,69,86);
    private static final int[] DAMAGE = {8,4,4,9,6};
    private TestSequence() {}
    /** Allow gravity and floor contact even when the supporting block disappears. */
    public static Vec3d grounded(Vec3d velocity) {
        if (velocity.y >= 0) return Vec3d.ZERO;
        return velocity.x == 0 && velocity.z == 0 ? velocity : new Vec3d(0, velocity.y, 0);
    }

    public static int hit(int i) { return TIMELINE.hit(i); }
    public static int launch(int i) { return hit(i) - (i == 1 || i == 2 ? 3 : 4); }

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
