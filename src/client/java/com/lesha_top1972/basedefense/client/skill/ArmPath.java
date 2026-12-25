package com.lesha_top1972.basedefense.client.skill;

import org.joml.Vector3f;

/**
 * Camera-space animation layer. One clip may contain multiple swings.
 * Apply before IK so joints stay connected at any playback speed.
 * Tracks are offsets from the base pose, in blocks (pole is a direction).
 */
record ArmPath(Curve shoulder, Curve pole, Curve tip) {
    record Curve(Motion.Track x, Motion.Track y, Motion.Track z) {
        // Keys: tick, x, y, z. Keep timing identical across the three axes.
        static Curve keys(float... frames) {
            if (frames.length % 4 != 0 || frames.length < 8) throw new IllegalArgumentException("tick/x/y/z");
            return new Curve(axis(frames,1), axis(frames,2), axis(frames,3));
        }

        private static Motion.Track axis(float[] frames, int index) {
            float[] pairs = new float[frames.length / 2];
            for (int i=0; i<frames.length; i+=4) {
                pairs[i/2] = frames[i];
                pairs[i/2+1] = frames[i+index];
            }
            return new Motion.Track(pairs);
        }

        void add(Vector3f point, float t, float weight) {
            point.add(x.at(t)*weight, y.at(t)*weight, z.at(t)*weight);
        }
    }

    void apply(float t, float weight, Vector3f anchor, Vector3f elbowDirection, Vector3f target) {
        shoulder.add(anchor,t,weight);
        pole.add(elbowDirection,t,weight);
        tip.add(target,t,weight);
    }

    // Ease into the reach limit. A hard clamp makes the elbow snap when
    // a fast target crosses the fully extended position.
    static void soften(Vector3f anchor, Vector3f target, float unit, float lengthScale) {
        float limit = (BlockyArm.UP + BlockyArm.FORE)*unit*lengthScale*.999f;
        float zone = limit*.065f;
        float distance = anchor.distance(target);
        if (distance <= limit-zone) return;
        float length = limit-zone*(float)Math.exp(-(distance-limit+zone)/zone);
        target.sub(anchor).mul(length/distance).add(anchor);
    }

    // Lift the elbow ahead of the fist. Lead with the shoulder, then pull the
    // hand back past the guard before allowing the shoulder to settle.
    static final ArmPath CROSS = new ArmPath(
            Curve.keys(0,0,0,0,
                    1.6f,.025f,.045f,.055f,
                    6.8f,.155f,.32f,-.045f,
                    8.8f,.18f,.4f,-.105f,
                    10.35f,.095f,.474f,-.315f,
                    11,.065f,.475f,-.435f,
                    13,-.055f,.44f,-.43f,
                    16,-.025f,.29f,-.22f,
                    21,.039f,.13f,-.062f,
                    27,0,0,0),
            Curve.keys(0,0,0,0,
                    4,.16f,.27f,-.08f,
                    8.3f,.48f,.85f,-.38f,
                    11,.53f,.94f,-.42f,
                    15,.4f,.77f,-.32f,
                    22,0,0,0),
            Curve.keys(0,0,0,0,
                    1.6f,.035f,-.042f,.083f,
                    5,.068f,.065f,.035f,
                    8.75f,.093f,.05f,.028f,
                    11,0,0,0,
                    13,-.19f,-.075f,.012f,
                    17,.045f,-.19f,.13f,
                    21,.037f,.019f,.037f,
                    27,0,0,0));

    static final Curve OFFHAND = Curve.keys(0,0,0,0,
            1.6f,-.02f,-.028f,.074f,
            7.5f,.042f,.061f,-.17f,
            11,-.105f,-.084f,.095f,
            16,-.015f,.026f,.016f,
            22,0,0,0);
}
