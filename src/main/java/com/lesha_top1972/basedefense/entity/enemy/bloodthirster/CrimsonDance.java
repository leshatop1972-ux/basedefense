package com.lesha_top1972.basedefense.entity.enemy.bloodthirster;

/** Единая шкала в тиках. Положительные углы — влево от взгляда. */
public enum CrimsonDance {
    LASH("lash", 59, 12, 26,
            new Cut(18, 24, -85, 88, 8, 9, .22, false),
            new Cut(36, 42, 100, -90, 9, 12, .95, false)),
    NEEDLE("needle", 48, 14, 24,
            new Cut(18, 20, 0, 0, 7, 6, .1, true),
            new Cut(30, 32, 0, 0, 11, 13, .8, true)),
    REVEL("revel", 98, 17, 39,
            new Cut(24, 34, -145, 215, 7, 5, .12, false),
            new Cut(39, 48, 215, -145, 8, 5, .12, false),
            new Cut(52, 60, -145, 215, 8.5, 6, .25, false),
            new Cut(78, 81, 0, 0, 13, 16, 1.25, true)),
    CLEAVE("cleave", 64, 16, 32,
            new Cut(23, 27, -54, 45, 6, 9, .18, false),
            new Cut(43, 46, 28, -32, 7, 17, 1.1, false)),
    FLANK("flank", 40, 12, 19, new Cut(18, 21, -35, 45, 5, 12, .7, false)),
    RETURN("return_cut", 45, 9, 21, new Cut(16, 23, 135, -140, 5.5, 13, .85, false)),
    FLOURISH("flourish", 65, 15, 29,
            new Cut(24, 26, 0, 0, 16, 12, .18, true),
            new Cut(39, 46, 42, -54, 14, 10, .9, false)),
    SCISSORS("scissors", 54, 15, 28,
            new Cut(23, 29, -83, 61, 5.6, 19, 1, false),
            new Cut(23, 29, 83, -61, 5.6, 19, 1, false)),
    BANQUET("banquet",92,10,38,
            new Cut(16,26,-150,210,8,9,.18,false),
            new Cut(35,45,210,-150,10,12,.2,false),
            new Cut(64,75,-170,190,12,18,1.45,false));

    public boolean clashAt(int tick) {
        int hit = switch(this) {
            case LASH, CLEAVE, SCISSORS, REVEL, FLOURISH -> cuts[0].start();
            default -> -1;
        };
        return tick >= hit-12 && tick < hit;
    }

    public final String clip;
    public final int length, lock, recovery;
    public final Cut[] cuts;
    private static final int FIRST_ID = 11; // сохранены сетевые номера существующих приёмов
    private static final CrimsonDance[] ALL = values();

    CrimsonDance(String clip, int length, int lock, int recovery, Cut... cuts) {
        this.clip = clip;
        this.length = length;
        this.lock = lock;
        this.recovery = recovery;
        this.cuts = cuts;
    }

    public int id() { return FIRST_ID + ordinal(); }
    public static CrimsonDance of(int id) {
        int i = id - FIRST_ID;
        return i >= 0 && i < ALL.length ? ALL[i] : null;
    }

    public record Cut(int start, int end, double from, double to, double reach, float damage,
                      double knock, boolean line) {
        public double angle(double t) {
            return from + (to - from) * Math.max(0, Math.min(1, (t - start + 1) / (end - start + 1)));
        }

        public boolean touches(int t, double degrees, double edge, double padding) {
            if (t < start || t > end || edge > reach) return false;
            if (line) return Math.abs(degrees) <= padding + Math.toDegrees(Math.atan2(.72, Math.max(.1, edge)));
            double center = (angle(t - 1) + angle(t)) * .5;
            return Math.abs(Math.IEEEremainder(degrees - center, 360)) <=
                    padding + 4 + Math.abs(angle(t) - center);
        }
    }
}
