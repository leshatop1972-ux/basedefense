package com.lesha_top1972.basedefense.effect;

/** Stored entirely in the vanilla status instance, including partial units. */
public final class BleedClock {
    private BleedClock(){}
    public static final int UNIT=200;
    public static int damage(int amplifier){return Math.min(3,amplifier)+1;}
    public static int extend(int remaining,int units){
        return (int)Math.min(Integer.MAX_VALUE,(long)remaining+(long)units*UNIT);
    }
    public static int badge(int ticks,int amplifier){
        int units=ticks<0?0:1+(ticks-1)/UNIT;
        return (units<<2)|Math.min(3,amplifier);
    }
    public static String label(int packed){
        return (packed<4?"∞":Integer.toString(packed>>>2))+"·"+((packed&3)+1);
    }
}
