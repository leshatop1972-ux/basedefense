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
                    11.6f,.115f,.27f,-.09f,
                    14.8f,.14f,.345f,-.145f,
                    16.35f,.056f,.416f,-.36f,
                    17,.014f,.385f,-.46f,
                    19,-.09f,.32f,-.48f,
                    22,.012f,.21f,-.24f,
                    27,.039f,.13f,-.062f,
                    33,0,0,0),
            Curve.keys(0,0,0,0,
                    6,.16f,.27f,-.08f,
                    14.3f,.48f,.85f,-.38f,
                    17,.53f,.94f,-.42f,
                    21,.4f,.77f,-.32f,
                    28,0,0,0),
            Curve.keys(0,0,0,0,
                    1.6f,.035f,-.042f,.083f,
                    8,.012f,.108f,-.045f,
                    14.75f,-.044f,.027f,-.074f,
                    17,.062f,.005f,0,
                    19,-.084f,-.11f,-.052f,
                    23,.117f,-.134f,.042f,
                    27,.037f,.019f,.037f,
                    33,0,0,0));

    static final Curve OFFHAND = Curve.keys(0,0,0,0,
            1.6f,.01f,.057f,.068f,
            13,-.048f,.029f,-.144f,
            17,-.079f,-.073f,.02f,
            22,-.015f,.026f,.016f,
            28,0,0,0);

    // The guard leads while loading the rear hand. Pull the lead shoulder
    // back as the other shoulder passes it, before retracting the fist.
    private static final Curve LEAD_SHOULDER = Curve.keys(0,0,0,0,
            2,.035f,.13f,-.09f,
            12,.066f,.24f,-.29f,
            14.6f,.078f,.215f,-.27f,
            17,-.064f,.05f,.045f,
            21,-.026f,.11f,-.078f,
            29,0,0,0);

    private static final Motion.Track READY = new Motion.Track(0,1, 5,0, 24,0, 31,1);

    static void counter(float t, float weight, float impact, Vector3f right, Vector3f pole,
                        Vector3f fist, Vector3f left, Vector3f guard) {
        CROSS.apply(t,weight,right,pole,fist);
        OFFHAND.add(guard,t,weight);
        LEAD_SHOULDER.add(left,t,weight);
        // Keep a bend in both elbows while waiting for the incoming hit.
        float ready=READY.at(t)*weight;
        right.add(-.026f*ready,.14f*ready,-.168f*ready);
        left.add(.031f*ready,.16f*ready,-.18f*ready);
        float kick = impact*weight;
        right.add(.023f*kick,-.039f*kick,.075f*kick);
        fist.add(.019f*kick,.024f*kick,.091f*kick);
        guard.add(-.023f*kick,-.03f*kick,.022f*kick);
    }
}
