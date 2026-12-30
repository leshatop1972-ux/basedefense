package com.lesha_top1972.basedefense.weather;

/** Continuous sky palette, shared by sky, haze, lightmap and reflections. No game-state changes. */
public final class SkyPalette {
    public record Sample(float sunX,float sunY,float day,float twilight,float dawn,float violet) {}
    public static Sample sample(double skyAngle,float rain,long time) {
        double a=skyAngle*Math.PI*2;
        float x=(float)-Math.sin(a),y=(float)Math.cos(a);
        float day=smooth(-.22f,.55f,y);
        float twilight=smooth(-.36f,.02f,y)*(1-smooth(.12f,.62f,y));
        float dawn=smooth(-.4f,.4f,x);
        float storm=smooth(.76f,.99f,rain);
        // Whole fronts change character gradually, not a random flash of purple every frame.
        float variation=(float)(.55+.45*Math.sin(time*.00115));
        float violet=storm*(.24f+.66f*variation);
        return new Sample(x,y,day,twilight,dawn,violet);
    }
    private static float smooth(float lo,float hi,float x) {
        float t=WeatherModel.clamp((x-lo)/(hi-lo));
        return t*t*(3-2*t);
    }
    private SkyPalette(){}
}
