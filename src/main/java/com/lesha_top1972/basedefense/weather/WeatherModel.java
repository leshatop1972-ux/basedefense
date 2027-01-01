package com.lesha_top1972.basedefense.weather;

/** Pure shared model: normalized rain, convective intensity, accumulated surface wetness. */
public final class WeatherModel {
    public enum Mode { AUTO, CLEAR, DRIZZLE, RAIN, DOWNPOUR, STORM, SNOW, BLIZZARD }
    public static float approach(float v, float target, float step) {
        return Math.max(v - step, Math.min(v + step, target));
    }
    public static float rainTarget(Mode mode, boolean rain, boolean thunder, boolean heavy, int age) {
        if (mode != Mode.AUTO) return switch (mode) {
            case CLEAR -> 0f; case DRIZZLE -> .13f; case RAIN -> .58f;
            case DOWNPOUR -> .87f; case STORM, BLIZZARD -> 1f; case SNOW -> .58f; default -> 0f;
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
    public static boolean forcedSnow(Mode mode) { return mode==Mode.SNOW||mode==Mode.BLIZZARD; }
    /** Natural snowfall shares the synchronized intensity; a thick front becomes a blizzard, not a thunderstorm. */
    public static float blizzard(float precipitation) {
        float t=clamp((precipitation-.67f)/.25f);
        return t*t*(3-2*t);
    }
    public static double snowSlow(float precipitation,float wind,double against) {
        float storm=blizzard(precipitation);
        if(storm<=0)return 0;
        double base=.24*storm;
        double extra=.12*storm*Math.max(0,against)*clamp((wind-.35f)/.65f);
        return Math.min(.36,Math.round((base+extra)*50)*.02);
    }
    public static float storm(float rain) { return clamp((rain - .85f) / .15f); }
    public static float clamp(float v) { return Math.max(0, Math.min(1, v)); }
    /** Small world-relative GPU coordinates. Keep spatial and temporal phases continuous at wrap boundaries. */
    public static double wrap(double value,double period) {
        double x=value%period;
        return x<0?x+period:x;
    }
    public static float haze(float mist) {
        float t=clamp((mist-.10f)/.06f);
        return mist*t*t*(3-2*t);
    }
    /** The ordinary rain/snow front is .58; only severe events replace the vanilla sky's color. */
    public static float skyWeather(float rain) {
        float t=clamp((rain-.66f)/.21f);
        return t*t*(3-2*t);
    }
    public static float skyFog(float eternal) {
        float t=clamp((eternal-.015f)/.945f);
        return t*t*(3-2*t);
    }
    public static float skyPaletteStrength(float rain,float eternal) {
        return 1-(1-skyWeather(rain))*(1-skyFog(eternal));
    }
    public static float cloudShadow(float sunY,float rain,float eternal,int quality) {
        float t=clamp((eternal-.08f)/.40f);
        return clamp((sunY-.10f)/.37f)*(1-rain*.80f)*(quality==2?.24f:.17f)*(1-t*t*(3-2*t));
    }
    private WeatherModel() {}
}
