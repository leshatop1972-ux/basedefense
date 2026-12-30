package com.lesha_top1972.basedefense.client.weapon;

import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;

/** Chest space and sliding grips use the ordinary rigid spear solver. */
public final class StormMotion {
    private StormMotion(){}
    private static final float[][] KEYS={
        {0,44,5,2,0,6,-5.7f,77,19,10,10,8,.27f,0},
        // Brace the butt behind the hip. Feed the pole forward during the crossing.
        {5,72,12,6,-2,5,-7,81,8,11,14,-6,.58f,.12f},
        {11,36,24,-9,-2,6,-6,98,-11,11,15,-42,1.07f,.42f},
        {15,7,29,-13,-1,6,-6,98,-10,11,14,-76,1.27f,.75f},
        {16.6f,18,23,-11,0,5,-7,95,-6,10,11,-86,.72f,1.58f},
        {18,88,13,0,4,4,-5.7f,101,0,9,3,-94,1.24f,1.46f},
        {19.7f,154,11,12,2,4,-7,80,9,10,6,-115,1.29f,.84f},
        {23,161,17,13,0,5,-7,79,7,10,9,-126,1.14f,.34f},
        // Pivot under the shaft and catch it low on the opposite side.
        {27,134,20,10,-2,6,-6,81,-5,11,13,-83,.49f,1.7f},
        {31,89,26,3,-2,6,-6,88,-11,11,12,-31,.77f,1.05f},
        {35,51,31,-11,-1,6,-6,96,-13,11,10,-9,1.34f,.32f},
        {39,43,33,-14,-1,6,-6,99,-12,11,10,8,1.37f,.21f},
        // Draw the point up, take the weight on the rear hand. One free wheel.
        {43,29,12,-9,-2,4,-7,95,8,10,14,26,.83f,1.28f},
        {48,58,-7,-6,-1,2,-8,92,31,8,16,39,.33f,1.5f},
        {52,86,-11,0,0,2,-8,90,40,8,16,48,.28f,1.58f},
        {56,91,-5,1,0,2,-8,90,36,8,16,54,.42f,1.37f},
        {58,85,3,0,1,3,-7,86,28,8,10,48,.64f,1.51f},
        {60,87,19,0,4,4,-5.8f,101,-24,8,3,29,1.04f,1.44f},
        {62,106,24,7,2,5,-6,83,-30,9,7,6,1.08f,.86f},
        {65,138,26,12,0,6,-6,81,-20,10,9,-21,1.16f,.72f},
        {69,152,29,14,0,6,-6,80,-11,11,12,-52,1.35f,.31f},
        {73,147,24,13,-1,6,-6,81,-9,11,13,-49,1.26f,.12f},
        // Quiet sight line. Slide the rear grip to the ferrule, release the guide palm.
        {78,114,10,7,-2,5,-7,82,4,10,13,-22,.74f,.08f},
        {83,87,3,0,-3,4,-7,98,4,11,15,2,.48f,0},
        {89,81,9,-4,-3,4,-6.7f,95,1,11,16,12,.81f,.17f},
        {92,82,16,-4,-3,5,-6,95,0,11,15,8,1.08f,.45f},
        {93,85,20,-1,0,4,-6,99,0,10,10,2,1.14f,1.09f},
        {94,89,24,0,5,4,-5,103,0,8,1.6f,-6,1.38f,1.76f},
        {96,89,26,0,5,4,-5,103,0,8,1.6f,-14,1.4f,1.65f},
        {101,88,23,1,4,4,-5.4f,102,1,8,2,-21,1.34f,1.32f},
        {106,86,14,3,1,4,-6,96,4,10,7,-12,1.09f,.66f},
        {111,67,7,6,-2,5,-7,83,12,11,12,12,.68f,.24f},
        {116,39,4,0,0,6,-6,79,23,10,10,16,.38f,0},
        {120,44,5,2,0,6,-5.7f,77,19,10,10,8,.27f,0}
    };
    static float[] pose(float t){return sample(KEYS,t);}
    public static float lift(float t){
        float u=clamp((t-40)/29);
        return 4.48f*u*(1-u);
    }
    static float release(float t){
        return smooth((t-47)/3)-smooth((t-56)/2)+smooth((t-92)/2)-smooth((t-101)/5);
    }
    static SpearMotion.Rig rig(float[] v,float hip,float z,float armor,float t){
        var r=SpearMotion.solve(v,hip,z,armor);
        float free=release(t);
        if(free<=0)return r;
        if(t>90)return SpearMotion.drive(r,free,v[10]);
        return SpearMotion.flourish(r,free,360*smooth((t-50)/6),v[10]);
    }
}
