package com.lesha_top1972.basedefense.entity.enemy.bloodthirster;

import static com.lesha_top1972.basedefense.entity.enemy.bloodthirster.CrimsonDance.*;

/** Оцениваем уже сделанные шаги цели, без чтения ввода игрока. Один экземпляр на босса. */
final class BloodTactics {
    static final int LEFT=1, RIGHT=2, BACK=3, PRESS=4;
    private static final double[] SPEED = {0,0,0,.12,.32,.49,.56,.45,.28,.14,.06,0,0,0};
    private int tracked = -1;
    private double x,z,radial,lateral;
    private CrimsonDance last, previous;
    private boolean connected;

    void observe(int id, double targetX, double targetZ, double dx, double dz) {
        double vx=targetX-x, vz=targetZ-z;
        double distance=Math.max(.1, Math.hypot(dx,dz));
        if (id!=tracked || vx*vx+vz*vz>1) {
            radial=lateral=0;
        } else {
            radial=.76*radial+.24*(vx*dx+vz*dz)/distance;
            lateral=.76*lateral+.24*(vx*dz-vz*dx)/distance;
        }
        x=targetX;
        z=targetZ;
        tracked=id;
    }

    void remember(CrimsonDance move, boolean hit) {
        previous=last;
        last=move;
        connected=hit;
    }

    boolean closing() { return radial < -.095; }
    boolean escaping() { return radial > .085; }
    boolean circling() { return Math.abs(lateral)>.105; }
    int side(int fallback) { return circling() ? (lateral>0 ? 1 : -1) : fallback; }
    static double speed(int tick) { return tick>=0 && tick<SPEED.length ? SPEED[tick] : 0; }

    int reposition(double gap, boolean hitRecently, boolean aggressive, int side, int roll) {
        if (gap<3.1 && (hitRecently || closing() || roll<38)) return BACK;
        if (gap>6.2 && (escaping() || aggressive || roll<47)) return PRESS;
        if (gap<7.8 && (hitRecently || circling() || roll<35)) return side>0 ? LEFT : RIGHT;
        return 0;
    }

    int weight(CrimsonDance move, double gap, boolean armed, boolean group) {
        int base=switch (move) {
            case RETURN -> gap<5.2 ? (closing() || circling() ? 82 : 28) : 0;
            case LASH -> gap<8.2 ? (group || circling() ? 71 : 32) : 0;
            case FLANK -> gap>3 && gap<7 ? (escaping() ? 15 : 45) : 0;
            case NEEDLE -> gap>3 && gap<11 ? (circling() ? 10 : escaping() ? 67 : 35) : 0;
            case FLOURISH -> gap>6 && gap<16 ? (escaping() || gap>10 ? 69 : 25) : 0;
            case SCISSORS -> armed && gap<5.6 ? (closing() ? 73 : 37) : 0;
            case CLEAVE -> armed && gap<6.5 ? (escaping() ? 18 : 46) : 0;
            case REVEL -> armed && gap<9 ? (group ? 115 : 48) : 0;
        };
        if (base==0) return 0;
        if (move==previous) base=Math.max(1,base/3);
        if (connected && ((last==FLANK && (move==SCISSORS || move==RETURN))
                || (last==RETURN && (move==NEEDLE || move==LASH))
                || (last==LASH && (move==CLEAVE || move==FLANK))
                || (last==NEEDLE && move==FLOURISH))) base+=45;
        return base;
    }

}
