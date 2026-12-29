package com.lesha_top1972.basedefense.client.weapon;

import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;

/** Short draw, rising cut, suspended guard, reverse diagonal and quick seating. */
final class SeveranceMotion {
    private static final float[][] KEYS={
        REST,
        {4,4,8,-8,146,18,90, 14,-40,-7,.42f,1,1,0},
        {10,4,7,-8,146,18,90, 32,-51,-13,.72f,1,1,0},
        {16,4,7,-8,146,18,90, 39,-59,-16,.91f,1,1,0},
        {16.5f,3,9,-11,101,13,57, 41,-46,-13,.98f,.35f,1,0},
        {17,0,7,-13,13,-15,21, 31,-19,-6,.97f,0,1,0},
        {18,-4,4,-13,-16,-32,4, 17,14,3,.67f,0,1,.35f},
        {20,-10,0,-8,-58,-63,-31, -4,49,15,.78f,0,1,.12f},
        {23,-7,2,-13,-27,-46,-17, 9,38,13,.65f,0,1,0},
        {29,-8,1,-12,-33,-58,-26, 1,46,13,.54f,0,1,0},
        {35,-8,2,-13,-30,-50,-23, 8,36,9,.55f,0,1,0},
        {40,-8,2.6f,-12,-42,-40,-20, 12,29,6,.42f,0,1,0},
        {42,-8,3,-12,-38,-38,-35, 18,41,11,.68f,0,1,0},
        {47,-8,4,-13,-32,-22,-54, 33,58,16,.94f,0,1,0},
        {48,-7,8,-11,-43,-3,-68, 36,32,10,.98f,0,1,.3f},
        {49,1,4,-13,21,-35,-66, 15,-16,-8,.64f,0,1,1},
        {51,9,-1,-8,62,-52,-42, -6,-58,-19,.85f,0,1,.4f},
        {54,7,3,-12,34,-22,-23, 13,-48,-13,.79f,0,1,.26f},
        {60,7,6,-13,13,4,-12, 27,-39,-6,.88f,0,1,0},
        {66,6,5,-13,7,-5,-8, 21,-32,-5,.74f,0,1,0},
        {71,7,6,-13,24,9,-16, 31,-47,-13,.94f,0,1,0},
        {73,7,4,-12,14,-12,-19, 17,-39,-9,.81f,0,1,.24f},
        {76,8,5,-9,48,-6,-8, 20,-34,-6,.57f,0,1,.22f},
        {79,4,6,-9,101,0,36, 16,-40,-6,.34f,0,1,0},
        {81,4,7,-9,140,18,90, 20,-49,-8,.23f,.45f,1,0},
        {82,4,7,-8,146,18,90, 16,-43,-7,.16f,1,1,0},
        {85,5.45f,9.6f,-5.5f,164,12,90,1,-6,0,.09f,1,0,0}
    };
    static float[] pose(float t){return pose(t,CutDirection.LIVE);}
    static float[] pose(float t,CutDirection direction){
        float[] v=sample(KEYS,t);
        // Load from the front knee, lift through the draw, then settle on the far leg.
        float load=direction.lift()*pulse(t,6,15,17);
        float rise=direction.lift()*pulse(t,17,19,23);
        float suspend=direction.lift()*pulse(t,21,27,39);
        v[7]+=5*load-6*rise-4*suspend;
        v[9]-=4*load;
        v[2]-=1.8f*rise+1.3f*suspend;
        v[5]-=8*rise+9*suspend;
        v[10]+=.06f*load;
        // Return: coil without turning early. A small release at the last damage
        // tick keeps the long hold intact and avoids inserting another swing.
        float coil=direction.fracture()*(pulse(t,41,46,48)+pulse(t,62,70,72));
        float release=direction.fracture()*pulse(t,71.5f,73,77);
        v[7]+=6*coil-10*release;
        v[8]+=t<48?4*coil:-5*coil+6*release;
        v[2]+=1.1f*coil-1.8f*release;
        v[5]+=6*coil-11*release;
        v[10]+=.045f*coil;
        // Settle through the supporting leg while the blade stays in guard.
        float beat=pulse(t,23,24,27)+pulse(t,35,36,39)+pulse(t,54,55,58)+pulse(t,60,61,64);
        v[7]+=3.6f*beat;
        v[10]+=.07f*beat;
        return v; }
    static float opening(float t){ return smooth((t-7)/8)*(1-smooth((t-16)/.85f)); }
}
