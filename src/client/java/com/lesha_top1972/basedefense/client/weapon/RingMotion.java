package com.lesha_top1972.basedefense.client.weapon;

import static com.lesha_top1972.basedefense.client.weapon.HammerTracks.*;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;
import static com.lesha_top1972.basedefense.skill.SkillTimeline.RING;

/** Continuous two-hand score, same axes and grip constraints as HammerTracks. */
final class RingMotion {
    static final int TRACK=-2;
    static int beatIndex(float t){return t<18.5f?0:t<35?1:2;}
    // Keep the original strike speed around each contact. Take time out of
    // the long preparatory holds, never out of the head passing through the foe.
    static float score(float age){
        if(age<8)return age*17/8;
        if(age<14)return age+9;
        if(age<23)return 23+(age-14)*2;
        if(age<29)return age+18;
        if(age<41)return 47+(age-29)*14/12;
        if(age<48)return age+20;
        return 68+(age-48)*1.5f;
    }
    static float weight(float age,float carry){
        return (carry+(1-carry)*smooth(age/3))*smooth((RING.duration()-age)/5);
    }
    static float[] at(float age,float[] entry){
        var v=at(age);
        if(entry!=null && age<6){
            // Carry the previous swing through the outside hip. Lead with
            // the supporting leg, follow with the grip, then the heavy head.
            float legs=smooth(age/3.4f),chest=smooth(age/4.6f),hands=smooth(age/5.6f);
            for(int k=1;k<v.length;k++){
                float f=switch(k){
                    case PIVOT,STANCE,HEEL,LIFT,HIP,LOOK -> legs;
                    case TWIST,PITCH,BANK -> chest;
                    default -> hands;
                };
                v[k]=entry[k]+(v[k]-entry[k])*f;
            }
        }
        return v;
    }
    static float offset(float t){return t-RING.hit(beatIndex(t));}
    static float[] at(float age){
        float t=score(age),d=offset(age);
        // Dwell against the plate. Keep the incoming arc fast and the contact exact.
        float hold=(t<54?.72f:.89f)*(1-smooth(Math.abs(d)/(d<0?1.4f:t<54?3:4.5f)));
        float[] v=sample(SCORE,t-d*hold);
        // Each transfer leads with the hips. Hold the contact keys intact.
        float pull=pulse(t,1,10,18),drag=pulse(t,20,24,32);
        float scoop=pulse(t,31,39,44),rise=pulse(t,44,48,54);
        float chamber=pulse(t,49,57,63.7f),drive=pulse(t,64,68,77);
        v[PIVOT]+=12*pull-9*drag+6*scoop+9*rise+17*chamber;
        v[LOOK]+=-11*pull+7*drag-6*scoop-8*rise-13*chamber;
        v[BANK]+=-6*pull+6*drag+7*scoop-4*rise-7*chamber+5*drive;
        v[PITCH]+=7*pull+4*drag+6*scoop-4*rise+9*chamber+5*drive;
        v[ELEVATION]+=10*pull+6*rise+15*chamber+4*drive;
        v[HIP]+=1.25f*pull+.9f*scoop+1.7f*chamber-.66f*drive;
        v[STANCE]+=.21f*pull+.17f*chamber;
        v[HEEL]+=.37f*rise+.43f*drive;
        return v;
    }
    private static final float[][] SCORE={
        READY,
        // Drop the head, load the outside hip, train the eyes back on the target.
        {4,7,5,15,-6, 1,7,-6, 2,6,-12, 11,9, .68f,0,0,.4f,-4,.18f},
        {9,21,43,9,-14, 0,4,-7, -6,19,-22, 10,10, .94f,.2f,0,1.4f,-19,.33f},
        {13,31,57,-6,-12, -1,2,-7, -9,37,-34, 9,9, 1,.55f,0,1.7f,-28,.45f},
        {16,24,56,-8,-10, -1,1,-7, -9,45,-43, 8,8, .88f,1,0,1,-28,.37f},
        {18,6,31,6,-7, -1,2,-7, -6,36,-39, 8,6, .97f,1.4f,.04f,0,-19,.22f},
        {19.3f,-11,-10,13,-3, -2,3,-7, -3,23,-32, 8,4, 1.1f,1.6f,0,-1,-6,.12f},
        {20,-23,-39,17,0, -2.7f,4,-6.15f, 0,10,-25, 8,3.1f, 1.18f,1.25f,0,-1.45f,5,.07f},
        {21.6f,-39,-64,23,5, -2,5,-6, 6,1,-25, 8,3, 1.29f,1,0,-1.83f,20,.13f},
        {24,-51,-73,30,9, -1,6,-6, 9,-4,-24, 9,4, 1.36f,.37f,0,-1.5f,37,.25f},
        // Arc dies low. Slide the rear hand inward, plant the other foot, lift with the peen.
        {29,-44,-63,21,7, 1,6,-6, 7,-4,-21, 11,7, 1,.1f,0,-.7f,28,.27f},
        {34,-38,-58,16,4, 1,6,-6, 6,5,-24, 11,9, .8f,0,0,.4f,21,.19f},
        {39,-64,-68,28,15, -1,7,-6, 9,-6,-58, 9,6, 1.32f,.3f,0,1.2f,43,.4f},
        {41,-65,-67,30,12, -1,7,-6, 8,-7,-61, 8,5, 1.36f,.6f,0,.7f,41,.32f},
        {43,-45,-59,19,5, -2,6,-6, 6,-4,-45, 8,3, 1.19f,1,0,-1,27,.17f},
        {44,-29,-53,10,0, -2.4f,5.1f,-6.7f, 3,3,-34, 7.5f,3.1f, .89f,1.27f,0,-1.17f,16,.07f},
        {45.5f,-3,-21,-3,-5, -2,2,-7, -2,28,-36, 7,3, .67f,1.58f,.06f,-1,2,.15f},
        {48,24,15,-13,-11, -1,1,-7, -5,54,-42, 7,4, .41f,2,.11f,-.2f,-13,.28f},
        // Fold the shaft across the shoulder. Compress, then drive out along the line of sight.
        {51,30,29,-8,-8, 0,2,-7, -5,43,-28, 8,7, .56f,1,0,.8f,-23,.31f},
        {55,19,36,11,-8, 0,5,-7, -8,17,-10, 10,10, .94f,.3f,0,1.25f,-19,.26f},
        {59,11,27,20,-14, -1,5,-6, -9,12,-6, 10,11, 1.28f,.5f,0,1.65f,-16,.44f},
        {61,1,16,14,-9, -1,3,-7, -3,16,-4, 9,10, 1.17f,1,0,1,-14,.37f},
        {62.6f,-7,4,10,-6, -2,3,-7, 2,16,-2, 8,9, .96f,1.5f,.05f,-.2f,-6,.21f},
        {63.45f,-13,-17,12,-3, -2,3,-7, 2,14,-2, 8,6, 1.08f,1.6f,.02f,-.8f,0,.14f},
        {64,-20,-42,14,0, -2.8f,4,-6.2f, -1,8,-2, 7.6f,2.8f, 1.19f,1.22f,0,-1.45f,10,.04f},
        {66,-26,-47,21,3, -3,4,-6, 0,8,-7, 7,2.6f, 1.34f,.82f,0,-2,16,.06f},
        {70,-27,-48,22,4, -3,4,-6, 1,8,-9, 7,3, 1.36f,.5f,0,-2,19,.07f},
        {74,-25,-47,20,4, -2,5,-6, 2,6,-13, 8,4, 1.27f,.3f,0,-1.66f,18,.17f},
        {79,-15,-37,14,1, 0,6,-6, 3,3,-17, 10,7, .84f,.14f,0,-.74f,11,.24f},
        {83,-4,-19,6,-3, 1,5,-6, 6,28,-22, 10,8, .44f,0,0,.1f,1,.14f},
        {86,0,-17,5,-3, .6f,6,-6.1f, 5,25,-20, 10,7, .3f,0,0,0,0,.08f}
    };
}
