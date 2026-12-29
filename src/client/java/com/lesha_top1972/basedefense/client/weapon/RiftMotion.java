package com.lesha_top1972.basedefense.client.weapon;

import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;

/** A low draw across the ribs. Arrest the wrist after the hips have passed the target. */
final class RiftMotion {
    private static final float[][] KEYS={
        REST,
        {3,4,7,-8,146,18,90, 11,-41,-6,.36f,1,1,0},
        {6,4,7,-8,146,18,90, 18,-49,-7,.59f,1,1,0},
        {11,4,7,-8,146,18,90, 32,-56,-12,.82f,1,1,0},
        {15,4,7,-8,146,18,90, 39,-63,-15,.97f,1,1,0},
        {16,4,7,-8,146,18,90, 42,-56,-12,1,1,1,0},
        {16.47f,3,7,-11,104,7,26, 40,-41,-9,1,.26f,1,0},
        {17,-2,6,-14,6,0,0, 33,-10,1,.97f,0,1,0},
        {17.65f,-9,5,-12,-53,-4,-5, 25,28,9,.9f,0,1,0},
        {19,-13,5,-5,-112,-8,-9, 22,56,14,.96f,0,1,0},
        {21,-12,6,-3,-128,-10,-12, 26,61,12,.89f,0,1,0},
        {24,-12,5,-4,-123,-11,-14, 20,54,9,.82f,0,1,0},
        {29,-11,4,-5,-116,-13,-26, 10,45,6,.67f,0,1,0},
        {32,-9,3,-9,-81,-18,-64, 6,30,4,.52f,0,1,0},
        {34,-4,5,-11,-19,-8,-82, 10,2,0,.39f,0,1,0},
        {36,4,6,-10,85,8,8, 16,-33,-4,.31f,0,1,0},
        {37.5f,4,7,-8,146,18,90, 15,-46,-8,.26f,1,1,0},
        {39,4,8,-7,150,16,90, 9,-31,-5,.21f,1,.86f,0},
        {41,5.45f,9.6f,-5.5f,164,12,90,1,-6,0,.09f,1,0,0}
    };
    static float opening(float t){return smooth((t-5)/10)*(1-smooth((t-16)/.7f));}
    static float glance(float t){return pulse(t,19,27,36);}
    static float[] pose(float t,CutDirection art){
        float[] v=sample(KEYS,t);
        float recoil=art.lift()*pulse(t,17,21,32);
        v[5]-=20*recoil;
        v[7]-=8*recoil;
        v[2]-=2*recoil;
        v[8]+=5*art.fracture()*pulse(t,17,19,25);
        return v;
    }
}
