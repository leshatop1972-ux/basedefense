package com.lesha_top1972.basedefense.client.skill;

/**
 * Позы навыков на блочных руках (BlockyArm). АВТОГЕНЕРАЦИЯ: tools/skill_rig_gen.py — правь там.
 * 3‑е лицо: px модели от шеи, y вниз, вперёд −z; вектор: gR hR bR gL hL bL (по 3), lean, twist, legLpitch, legRpitch,
 * legLroll, legRroll, drop, 0. 1‑е лицо: блоки в камере; вектор: gR hR bR gL hL bL.
 */
final class SkillRigKeys {

    private SkillRigKeys() {
    }

    static final int REST = 0;
    static final int BLOCK = 1;
    static final int BT_GUARD = 2;
    static final int BT_WIND = 3;
    static final int BT_STRIKE = 4;
    static final int BT_MID = 5;

    static final float[][] TP = {
            {-6.600f, 11.300f, -0.800f, 0.000f, 1.000f, 0.000f, -1.000f, 0.000f, 0.000f, 6.600f, 11.300f, -0.800f, 0.000f, 1.000f, 0.000f, 1.000f, 0.000f, 0.000f, 0.000f, 0.000f, 0.000f, 0.000f, 0.000f, 0.000f, 0.000f, 0.000f},   // REST
            {0.600f, 0.400f, -4.600f, -0.849f, -0.472f, -0.236f, 0.000f, -0.958f, -0.287f, -0.800f, -1.100f, -5.600f, 0.849f, -0.472f, -0.236f, 0.000f, -0.958f, -0.287f, 0.100f, 0.000f, 0.000f, 0.000f, 0.000f, 0.000f, 0.500f, 0.000f},   // BLOCK
            {-3.400f, -1.800f, -5.200f, 0.000f, -0.928f, -0.371f, -0.482f, 0.000f, -0.876f, 3.200f, -2.400f, -6.200f, 0.000f, -0.928f, -0.371f, 0.482f, 0.000f, -0.876f, 0.220f, 0.220f, -0.400f, 0.320f, -0.100f, 0.100f, 1.400f, 0.000f},   // BT_GUARD
            {-6.700f, 3.400f, -2.300f, 0.000f, -0.119f, -0.993f, 0.000f, -1.000f, 0.000f, 3.000f, -2.200f, -6.000f, 0.000f, -0.928f, -0.371f, 0.482f, 0.000f, -0.876f, 0.090f, 0.840f, -0.450f, 0.380f, -0.120f, 0.120f, 2.450f, 0.000f},   // BT_WIND
            {-2.200f, -1.200f, -11.200f, 0.000f, -0.050f, -0.999f, 0.000f, -1.000f, 0.000f, 3.400f, -1.600f, -4.600f, 0.000f, -0.958f, -0.287f, 0.482f, 0.000f, -0.876f, 0.425f, -0.680f, -0.500f, 0.420f, -0.120f, 0.120f, 2.000f, 0.000f},   // BT_STRIKE
            {-6.400f, 3.400f, -6.800f, 0.000f, -0.100f, -0.995f, 0.000f, -1.000f, 0.000f, 3.200f, -2.200f, -5.600f, 0.000f, -0.928f, -0.371f, 0.482f, 0.000f, -0.876f, 0.260f, 0.050f, -0.480f, 0.400f, -0.120f, 0.120f, 1.900f, 0.000f},   // BT_MID
    };
    static final float[][] FP = {
            {0.420f, -0.620f, -0.420f, 0.000f, 0.330f, -0.944f, -0.600f, 0.800f, 0.000f, -0.420f, -0.620f, -0.420f, 0.000f, 0.330f, -0.944f, 0.600f, 0.800f, 0.000f},   // REST
            {-0.060f, -0.120f, -0.500f, -0.786f, 0.437f, -0.437f, 0.000f, 0.848f, 0.530f, 0.080f, -0.220f, -0.550f, 0.786f, 0.437f, -0.437f, 0.000f, 0.848f, 0.530f},   // BLOCK
            {0.130f, -0.100f, -0.600f, -0.051f, 0.913f, -0.406f, 0.858f, 0.101f, -0.504f, -0.130f, -0.110f, -0.620f, 0.051f, 0.913f, -0.406f, -0.858f, 0.101f, -0.504f},   // BT_GUARD
            {0.460f, -0.340f, -0.250f, 0.000f, 0.100f, -0.995f, 0.000f, 1.000f, 0.000f, -0.130f, -0.110f, -0.620f, 0.051f, 0.913f, -0.406f, -0.858f, 0.101f, -0.504f},   // BT_WIND
            {0.050f, -0.120f, -0.950f, 0.000f, 0.050f, -0.999f, 0.000f, 1.000f, 0.000f, -0.180f, -0.120f, -0.520f, 0.051f, 0.913f, -0.406f, -0.858f, 0.101f, -0.504f},   // BT_STRIKE
            {0.420f, -0.300f, -0.660f, 0.000f, 0.080f, -0.997f, 0.000f, 1.000f, 0.000f, -0.130f, -0.110f, -0.620f, 0.051f, 0.913f, -0.406f, -0.858f, 0.101f, -0.504f},   // BT_MID
    };

    static final float[] SH_R = {-6.000f, 2.000f, 0.000f};
    static final float[] SH_L = {6.000f, 2.000f, 0.000f};
    static final float[] POLE_R = {-0.450f, 1.000f, 0.150f};
    static final float[] POLE_L = {0.450f, 1.000f, 0.150f};
    static final float[] FP_ANCHOR_R = {0.400f, -0.500f, 0.120f};
    static final float[] FP_ANCHOR_L = {-0.400f, -0.500f, 0.120f};
    static final float[] FP_POLE_R = {0.550f, -1.000f, 0.450f};
    static final float[] FP_POLE_L = {-0.550f, -1.000f, 0.450f};
    static final float FP_UNIT = 0.058750f;
    static final float FP_LM = 1.200f;
    static final float FP_WIDTH = 0.720f;
    /** px от середины кулака до конца руки. */
    static final float TIP = 1.500f;
}
