package com.lesha_top1972.basedefense.weather;

/** Pure shared model: normalized rain, convective intensity, accumulated surface wetness. */
public final class WeatherModel {
    public enum Mode { AUTO, CLEAR, DRIZZLE, RAIN, DOWNPOUR, STORM }
    public static float approach(float v, float target, float step) {
        return Math.max(v - step, Math.min(v + step, target));
    }
    public static float rainTarget(Mode mode, boolean rain, boolean thunder, boolean heavy, int age) {
        if (mode != Mode.AUTO) return switch (mode) {
            case CLEAR -> 0f; case DRIZZLE -> .13f; case RAIN -> .58f;
            case DOWNPOUR -> .87f; case STORM -> 1f; default -> 0f;
        };
        if (!rain) return 0;
        if (age < 100) return .035f;
        if (age < 260) return .13f;
        if (thunder && age >= 600) return 1f;
        if (heavy && age >= 600) return .87f;
        return .58f;
    }
    public static float wetness(float wet, float rain) {
        return clamp(wet + (rain > .12f ? rain * .00057f : -.00016f));
    }
    public static float strength(float rain, long time, long seed) {
        double t = (time + (seed & 65535)) / 20.0;
        double gust = .52 + .25 * Math.sin(t * .37) + .17 * Math.sin(t * .81 + 2.4) + .06 * Math.sin(t * 1.43);
        // Clear: absolutely silent. Drizzle: nearly vertical fine drops.
        double intensity = Math.max(0, (rain-.065)/.935);
        return clamp((float)(intensity*intensity*(.54+.46*gust)));
    }
    public static double direction(long time, long seed) {
        return (seed & 65535) / 65536.0 * Math.PI * 2 + .7 * Math.sin(time / 1800.0) + .32 * Math.sin(time / 510.0);
    }
    public static double slow(float rain, float wind, double against) {
        if (rain <= .66f) return 0;
        double base = Math.min(.20, (rain - .66) / .20 * .20);
        return Math.min(.30, Math.round((base + Math.max(0, against) * Math.max(0, wind - .55) * .27) * 100 / 2) * .02);
    }
    public static float storm(float rain) { return clamp((rain - .85f) / .15f); }
    public static float clamp(float v) { return Math.max(0, Math.min(1, v)); }
    private WeatherModel() {}
}
