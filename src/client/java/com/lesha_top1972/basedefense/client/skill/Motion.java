package com.lesha_top1972.basedefense.client.skill;

import static com.lesha_top1972.basedefense.skill.SkillTimeline.COUNTER;

/** A scalar track in fractional server ticks. No mutable playback cursor: safe for
 * multiple players, render passes, slow motion and backward scrubbing. */
final class Motion {
    private Motion() {}

    static final class Track {
        private final float[] keys;
        private final float[] defaults;
        int count() { return keys.length/2; }
        float tick(int key) { return keys[key*2]; }
        float value(int key) { return keys[key*2+1]; }
        void reset() { System.arraycopy(defaults,0,keys,0,keys.length); }
        float[] snapshot() { return keys.clone(); }
        boolean accepts(int i, float value) {
            if (!Float.isFinite(value)) return false;
            if ((i&1)==0 || i==1 || i==keys.length-1 || (this==FIST && tick(i/2)==COUNTER.hit(0)))
                return value==defaults[i];
            return value>=defaults[i]-.35f && value<=defaults[i]+.35f;
        }
        void edit(int key, float v) {
            if (key<=0 || key>=count()-1 || !Float.isFinite(v)) return;
            int i=key*2+1;
            if (this==FIST && tick(key)==COUNTER.hit(0)) return; // keep the server contact pose locked
            keys[i]=Math.max(defaults[i]-.35f,Math.min(defaults[i]+.35f,v));
        }
        Track(float... pairs) {
            if (pairs.length < 4 || pairs.length % 2 != 0) throw new IllegalArgumentException("time/value pairs");
            keys = pairs.clone();
            defaults = pairs.clone();
            for (int i = 0; i < keys.length; i++) {
                if (!Float.isFinite(keys[i]) || (i >= 2 && i % 2 == 0 && keys[i] <= keys[i-2]))
                    throw new IllegalArgumentException("invalid key " + i);
            }
        }

        // Monotone cubic Hermite: no overshoot beyond an authored extremum.
        private float slope(int i) {
            if (i == 0 || i + 2 >= keys.length) return 0;
            float a = (keys[i+1]-keys[i-1])/(keys[i]-keys[i-2]);
            float b = (keys[i+3]-keys[i+1])/(keys[i+2]-keys[i]);
            return a*b <= 0 ? 0 : 2*a*b/(a+b);
        }

        float at(float t) {
            if (t <= keys[0]) return keys[1];
            for (int i = 2; i < keys.length; i += 2) {
                if (t > keys[i]) continue;
                float d = keys[i]-keys[i-2], u = (t-keys[i-2])/d;
                float a = keys[i-1], b = keys[i+1];
                return a + (b-a)*u*u*(3-2*u) +
                        d*u*(1-u)*((1-u)*slope(i-2)-u*slope(i));
            }
            return keys[keys.length-1];
        }
    }

    // Values 0, 1, 2 select guard, load, contact. The pelvis initiates the turn.
    static final Track HIPS = new Track(0,0, 2,.28f, 6.9f,1, 9.95f,2, 14,2.04f, 21,.48f, 30,0);
    static final Track SPINE = new Track(0,0, 2,.12f, 8.2f,1, 10.65f,2, 14,2.14f, 20,.64f, 30,0);
    static final Track FIST = new Track(0,0, 2,0, 8.75f,1, 9.55f,1.16f, 10.55f,1.86f, COUNTER.hit(0),2, 14,1.68f, 18,.34f, 25,0);
    static final Track GUARD = new Track(0,0, 2,.5f, 7,1, 10.3f,2, 14,1.9f, 22,0);
    static final Track TRANSFER = new Track(0,0, 2,.65f, 7,2.38f, 8.6f,1.35f, 10.75f,-3.1f, 13,-3.65f, 22,.16f, 30,0);
    static final Track SHOULDER = new Track(0,0, 2,.4f, 8.6f,1f, 11,-1.85f, 14,-1.9f, 21,.22f, 30,0);
    static final Track WRIST = new Track(0,0, 8,-.14f, 10,.12f, 11,.38f, 14,.4f, 21,.2f, 28,0);
    static final Track RECOIL = new Track(0,0, 1.6f,-.19f, 5,0, 11,.04f, 14,.065f, 24,0);
    static final Track YAW = new Track(0,0, 2,.6f, 8.4f,5.6f, 10.85f,-1.85f, 13,-4.35f, 18,.38f, 29,0);
    static final Track PITCH = new Track(0,0, 1.5f,-1.3f, 7,2.45f, 10.85f,-1.65f, 13,1.45f, 18,-.16f, 26,0);

    // Step back onto the rear foot, drive off it, plant the lead foot and catch up.
    static final Track REAR = new Track(0,0, 2,0, 5.5f,2, 9,2, 13,0, 16,-2.4f, 25,0);
    static final Track LEAD = new Track(0,0, 6,1.5f, 8,1.1f, 10.6f,-3.5f, 17,-3.5f, 24,0);
    static final Track REAR_UP = new Track(0,0, 1,0, 3.6f,1.7f, 5.5f,0, 9,0, 12,1.25f, 16,0, 26,0);
    static final Track LEAD_UP = new Track(0,0, 6,0, 8.8f,2.7f, 10.6f,0, 17,0, 20,1.55f, 24,0);
    static final Track BANK = new Track(0,0, 3,-.085f, 7.5f,-.2f, 10,.035f, 13,.21f, 19,-.045f, 27,0);
    static final Track FOLLOW = new Track(0,0, 11,0, 14,1, 19,0);
    static final Track DIP = new Track(0,0, 2,-.035f, 7,-.16f, 10,-.02f, 12,-.095f, 19,-.02f, 27,0);

    // Sample in real animation time: the shoulder absorbs load even during hit stop.
    private static final Track IMPACT = new Track(0,0, .85f,1, 2.3f,-.16f, 4.5f,0);
    static float impact(float t, float confirmedAt) {
        return confirmedAt < 0 || confirmedAt > 14 ? 0 : IMPACT.at(t-Math.max(COUNTER.hit(0),confirmedAt));
    }

    static float contactTime(float t, float confirmedAt) {
        if (confirmedAt < 0 || confirmedAt > 14 || t < COUNTER.hit(0) || t >= 18) return t;
        // Never rewind a punch when the confirmation arrives late.
        float start = Math.max(COUNTER.hit(0),confirmedAt);
        if (t <= start) return t;
        return t < start+1.6f ? start : start+(t-start-1.6f)*(18-start)/(18-start-1.6f);
    }

    static float[] sample(float[][] poses, float weight, float t, int size) {
        float[] v = new float[size];
        float fist = FIST.at(t), guard = GUARD.at(t), spine = SPINE.at(t), hips = HIPS.at(t);
        for (int i=0; i<size; i++) {
            float p = i<9 ? fist : i<18 ? guard : i<20 ? spine : hips;
            float g = poses[SkillRigKeys.BT_GUARD][i], a = poses[SkillRigKeys.BT_WIND][i];
            float b = poses[SkillRigKeys.BT_STRIKE][i], value;
            if (p <= 1) value = g+(a-g)*p;
            else if (i<9 && p<2 && t<=COUNTER.hit(0)) {
                float u=p-1;
                value = a*(1-u)*(1-u)+2*u*(1-u)*poses[SkillRigKeys.BT_MID][i]+b*u*u;
            } else value = a+(b-a)*(p-1);
            // Recover directly to guard instead of replaying the windup backwards.
            if (t>14) {
                Track track = i<9 ? FIST : i<18 ? GUARD : i<20 ? SPINE : HIPS;
                float peak = track.at(14);
                float end = a+(b-a)*(peak-1);
                value = g+(end-g)*Math.max(0,Math.min(1,p/peak));
            }
            float rest = poses[SkillRigKeys.REST][i];
            v[i] = rest+(value-rest)*weight;
        }
        if (size>18) v[18]+=RECOIL.at(t)*weight;
        return v;
    }
}
