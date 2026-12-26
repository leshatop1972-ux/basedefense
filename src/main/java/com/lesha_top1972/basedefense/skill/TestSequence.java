package com.lesha_top1972.basedefense.skill;

/** One clock for server contacts, animation accents and blade ignition. Times in ticks. */
public final class TestSequence {
    public static final int LENGTH = 102, COUNT = 5, STACKS = 7;
    public static final SkillTimeline TIMELINE = new SkillTimeline(LENGTH,32,41,49,69,86);
    private static final int[] DAMAGE = {8,4,4,9,6};
    private TestSequence() {}
    public static int hit(int i) { return TIMELINE.hit(i); }
    public static int launch(int i) { return hit(i) - (i == 1 || i == 2 ? 1 : 2); }
    public static float multiplier(int inner, boolean full) {
        return 1 + .02f * Math.max(0, Math.min(25, inner)) + (full ? .25f : 0);
    }
    public static float damage(int i, float scale) { return DAMAGE[i] * scale; }
}
