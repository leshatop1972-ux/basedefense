package com.lesha_top1972.basedefense.skill;

/** Shared clip markers, in server ticks. One immutable definition per action.
 * Each cast owns its own cursor. Client scrubbing never dispatches hits. */
public final class SkillTimeline {
    public static final SkillTimeline STORM = new SkillTimeline(120,18,60,94);
    public static final SkillTimeline RING = new SkillTimeline(86, 20, 44, 64);
    public static final SkillTimeline COUNTER = new SkillTimeline(36, 17);
    private final int duration;
    private final int[] hits;

    public SkillTimeline(int duration, int... contacts) {
        if (duration < 1) throw new IllegalArgumentException("duration");
        this.duration = duration;
        hits = contacts.clone();
        for (int i=0; i<hits.length; i++) {
            if (hits[i]<0 || hits[i]>=duration || (i>0 && hits[i]<=hits[i-1]))
                throw new IllegalArgumentException("Invalid contact at index " + i);
        }
    }

    public int duration() { return duration; }
    public int count() { return hits.length; }
    public int hit(int index) { return hits[index]; }

    public final class Cursor {
        private int next;
        private Cursor() {}

        /** Drain in order even if an update skipped a marker. Advance before
         * damage callbacks, which can themselves trigger combat events. */
        public int poll(int elapsed) {
            return next < hits.length && elapsed >= hits[next] ? next++ : -1;
        }
    }

    public Cursor start() { return new Cursor(); }
}
