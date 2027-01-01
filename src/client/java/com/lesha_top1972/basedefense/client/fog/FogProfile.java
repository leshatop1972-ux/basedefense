package com.lesha_top1972.basedefense.client.fog;

/** The shared visual curve for distance fog and the depth-resolved volume. No gameplay changes. */
public final class FogProfile {
    private FogProfile() {}
    private static float clamp(float light) {return Math.max(0,Math.min(1,light));}
    public static float end(float light) {
        return 9f+24f*(float)Math.pow(clamp(light),1.5);
    }
    public static float start(float light) {
        float l=clamp(light);
        return 2.4f+8.6f*l*l;
    }
}
