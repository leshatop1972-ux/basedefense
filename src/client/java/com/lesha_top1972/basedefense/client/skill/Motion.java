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
    static final Track HIPS = new Track(0,0, 2,.28f, 11.8f,1, 15.95f,2, 20,2.04f, 27,.48f, 36,0);
    static final Track SPINE = new Track(0,0, 2,.12f, 14.2f,1, 16.65f,2, 20,2.14f, 26,.64f, 36,0);
    static final Track FIST = new Track(0,0, 2,0, 14.75f,1, 15.55f,1.16f, 16.55f,1.86f, COUNTER.hit(0),2, 20,1.68f, 24,.34f, 31,0);
    static final Track GUARD = new Track(0,0, 2,.5f, 12,1, 16.3f,2, 20,1.9f, 28,0);
    static final Track TRANSFER = new Track(0,0, 2,.65f, 12,2.38f, 14.6f,1.35f, 16.75f,-3.1f, 19,-3.65f, 28,.16f, 36,0);
    static final Track SHOULDER = new Track(0,0, 2,.4f, 14.6f,1f, 17,-1.85f, 20,-1.9f, 27,.22f, 36,0);
    static final Track WRIST = new Track(0,0, 14,-.14f, 16,.12f, 17,.38f, 20,.4f, 27,.2f, 34,0);
    static final Track RECOIL = new Track(0,0, 1.6f,-.19f, 8,0, 17,.04f, 20,.065f, 30,0);
    static final Track YAW = new Track(0,0, 2,.6f, 14.4f,5.6f, 16.85f,-1.85f, 19,-4.35f, 24,.38f, 35,0);
    static final Track PITCH = new Track(0,0, 1.5f,-1.3f, 12,2.45f, 16.85f,-1.65f, 19,1.45f, 24,-.16f, 32,0);

    // Step back onto the rear foot, drive off it, plant the lead foot and catch up.
    static final Track REAR = new Track(0,0, 2,0, 9,2, 15,2, 19,0, 22,-2.4f, 31,0);
    static final Track LEAD = new Track(0,0, 10,1.5f, 14,1.1f, 16.6f,-3.5f, 23,-3.5f, 30,0);
    static final Track REAR_UP = new Track(0,0, 1,0, 5.2f,1.7f, 9,0, 15,0, 18,1.25f, 22,0, 32,0);
    static final Track LEAD_UP = new Track(0,0, 10,0, 14.8f,2.7f, 16.6f,0, 23,0, 26,1.55f, 30,0);
    static final Track BANK = new Track(0,0, 4,-.085f, 13,-.2f, 16,.035f, 19,.21f, 25,-.045f, 33,0);
    static final Track FOLLOW = new Track(0,0, 17,0, 20,1, 25,0);
    static final Track DIP = new Track(0,0, 2,-.035f, 12,-.16f, 16,-.02f, 18,-.095f, 25,-.02f, 33,0);

    // Sample in real animation time: the shoulder absorbs load even during hit stop.
    private static final Track IMPACT = new Track(0,0, .85f,1, 2.3f,-.16f, 4.5f,0);
    static float impact(float t, float confirmedAt) {
        return confirmedAt < 0 || confirmedAt > 20 ? 0 : IMPACT.at(t-Math.max(COUNTER.hit(0),confirmedAt));
    }

    static float contactTime(float t, float confirmedAt) {
        if (confirmedAt < 0 || confirmedAt > 20 || t < COUNTER.hit(0) || t >= 24) return t;
        // Never rewind a punch when the confirmation arrives late.
        float start = Math.max(COUNTER.hit(0),confirmedAt);
        if (t <= start) return t;
        float release = start + 2.15f;
        if (t <= release) return start;
        return Math.min(t, start + (t-release)*(24-start)/(24-release));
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
            if (t>20) {
                Track track = i<9 ? FIST : i<18 ? GUARD : i<20 ? SPINE : HIPS;
                float peak = track.at(20);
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
