package com.lesha_top1972.basedefense.client.item;

/** A single score in ticks for both camera views. The syringe is full until contact. */
public final class SyringeMotion {
    private SyringeMotion() {}
    public static float ease(float time, float start, float end) {
        float t = Math.max(0, Math.min(1, (time - start) / (end - start)));
        return t * t * (3 - 2 * t);
    }
    public static float lift(float t) { return ease(t, 0, 14) * (1 - ease(t, 68, 80)); }
    public static float approach(float t) { return ease(t, 14, 32) * (1 - ease(t, 62, 70)); }
    public static float press(float t) { return ease(t, 38, 60); }
    public static float recoil(float t) { return ease(t, 32, 34) * (1 - ease(t, 34, 39)); }
}
