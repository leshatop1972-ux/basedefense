package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.skill.HandCombo;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/** Model pixels. Pitch/yaw/bank in degrees, crouch, hip travel, lead/rear
 * soles and lifts, then each fist relative to its own turned shoulder.
 * The hips lead the hands. Closely spaced contact keys leave room for recoil. */
final class HandMotion {
    private static final float[][] BREAK={
        {0, 4, 12, 0,1,0,-2,2,0,0,   1,4,-6, -2,1,-6},
        {4,15,-27,-7,3,1,-2,3,2,0,   2,-1,-6, 2,3,-4},
        {7,20,  7, 3,3,-1,-5,3,1,0,  2,0,-6, 1,1,-7},
        {9,17, 39, 8,2,-2,-5,3,0,1,  1,2,-5,-4,-2,-9},
        {10,16,43,7,2,-2,-5,3,0,1,   1,3,-5,-5,-2,-8},
        {13, 9,28, 2,2,0,-5,2,0,2,   0,2,-4,-2,0,-7},
        {17,18,49,11,4,1,-4,0,0,0,  -3,4,-3,-2,-2,-6},
        {20,24,12, 4,4,-1,-4,-1,0,2,-4,2,-7,-1,0,-5},
        {22,21,-46,-9,3,-2,-3,-4,1,0,4,0,-9,-1,2,-5},
        {23,19,-54,-11,3,-2,-3,-4,1,0,6,1,-7,0,2,-5},
        {26, 9,-36,-5,2,-1,0,-4,2,0,4,2,-5,-1,1,-5},
        {30, 6,-13, 0,1,0,2,-3,0,0, 2,-1,-6,-2,1,-6},
        {33, 0, 0, 0,0,0,0,0,0,0,   0,9,-2,0,9,-2}
    };
    private static final float[][] ECHO={
        {0, 4,12,0,1,0,-2,2,0,0,      2,2,-6,-2,1,-6},
        {4,22,-24,-9,4,1,-2,3,2,0,    2,-1,-6,0,5,-4},
        {6,26,  6,-3,4,-1,-5,3,1,0,   1,-2,-6,1,3,-6},
        {8,22, 34, 4,4,-2,-5,3,0,1,   0,0,-6,-4,1,-9},
        {9,22, 36, 4,4,-2,-5,3,0,1,   0,1,-6,-5,1,-8},
        {12,10,25,10,2,0,-5,1,0,2,   -3,2,-4,-2,3,-5},
        {15, 5,47,12,2,1,-5,0,0,0,   -6,0,-4,-2,-1,-6},
        {17,13,-8,0,2,-1,-5,0,0,1,   -3,-2,-8,-1,-1,-6},
        {18,12,-40,-9,2,-2,-5,1,0,2,  4,-3,-8,0,1,-4},
        {20,14,-56,-7,2,-2,-5,1,0,2,  7,-2,-5,0,3,-4},
        {24,19,-33,-6,3,0,-3,2,2,0,   2,1,-6,1,3,-4},
        {28,16,-21,-8,3,1,-4,2,1,0,   2,-1,-6,0,0,-5},
        {31,20,44, 6,2,-2,-5,3,0,2,   0,1,-5,-4,-1,-9},
        {33,19,46, 7,2,-2,-5,3,0,2,   0,2,-5,-4,-1,-9},
        {37, 9,19, 4,1,0,-4,2,0,0,    1,1,-5,-2,0,-7},
        // Empty beat, pull off the lead foot, gather against the rear hip.
        {43,-5,-14,-5,1,1,-2,3,1,0,   3,-2,-6,-3,-1,-6},
        {49, 8, 22, 4,3,2,-2,5,0,1,  -1,1,-5,1,0,-7},
        {55,17, 50,12,4,2,-4,5,1,0,  -4,4,-2,0,1,-8},
        {59,22, 58,14,5,2,-5,5,2,0,  -4,3,-3,-2,1,-8},
        {61,24, 38, 8,4,0,-5,5,0,1,  -2,2,-5,-2,-1,-6},
        {63,23,-12,-3,3,-2,-5,4,0,2,  1,0,-8,0,1,-5},
        {64,20,-48,-9,3,-3,-5,4,0,2,  4,-1,-9,0,2,-4},
        {66,20,-49,-9,3,-3,-5,4,0,2,  4,-1,-9,0,2,-4},
        {69,14,-39,-7,2,-1,-5,2,0,2,  4,0,-8,0,3,-5},
        {73, 7,-11,-2,2,0,-3,2,1,0,   2,1,-6,-2,0,-6},
        {78, 0,0,0,0,0,0,0,0,0,      0,9,-2,0,9,-2}
    };
    private static final float[][] TIDE={
        {0, 5, 7,0,1,0,-2,2,0,0,     2,1,-6,-2,2,-6},
        {5, 9,-31,-8,2,1,-2,3,2,0,   2,-1,-7,1,2,-4},
        {8,14,-18,-6,3,0,-5,3,1,0,   2,0,-6,0,0,-6},
        {11,13,39, 4,2,-2,-5,3,0,1,  1,0,-6,-4,-2,-9},
        {13,12,41, 6,2,-2,-5,3,0,1,  1,1,-6,-4,-2,-8},
        {17,15,18,-3,3,0,-5,2,0,1,   0,3,-5,-2,-1,-6},
        {21,26,33,-11,4,1,-5,2,0,0, -1,6,-3,-2,-2,-6},
        {25,31,49,-13,5,1,-5,2,0,0, -2,6,-4,-2,-2,-6},
        {27,25,14,-8,4,-1,-5,0,0,2,  1,5,-7,-1,-1,-6},
        {29, 8,-34,-5,2,-2,-4,-3,1,0,4,0,-9,0,1,-5},
        {31,-9,-49, 6,1,-1,-3,-3,2,0,4,-7,-6,0,2,-5},
        {33,-12,-50,8,1,0,-1,-3,1,0, 3,-8,-4,-1,3,-4},
        {37, 3,-23, 4,2,0,2,-3,0,0,  2,-3,-5,-2,1,-6},
        {42, 0,0,0,0,0,0,0,0,0,     0,9,-2,0,9,-2}
    };
    static float[] sample(HandCombo combo,float t){
        float[][] keys=switch(combo){case BREAK->BREAK;case ECHO->ECHO;case TIDE->TIDE;};
        int i=1;
        while(i<keys.length-1 && keys[i][0]<t)i++;
        float[] a=keys[i-1],b=keys[i],v=new float[a.length];
        float x=Math.min(1,Math.max(0,(t-a[0])/(b[0]-a[0])));
        for(int j=1;j<v.length;j++){
            float k=x+(j<6?.14f:j>=10?-.10f:0)*4*x*(1-x);
            v[j]=a[j]+(b[j]-a[j])*k*k*(3-2*k);
        }
        return v;
    }
    static void fists(SkillRig.St st,Matrix3f r,Vector3f neck,float[] key,float w,Score score,float time){
        for(int i=0;i<2;i++){
            boolean right=i==0;
            int side=right?-1:1, j=10+i*3;
            var shoulder=r.transform(new Vector3f(6*side,2,0)).add(neck);
            var tip=new Vector3f(shoulder).add(key[j]*w,9+(key[j+1]-9)*w,key[j+2]*w);
            tip.add(score.at(right?Score.Lane.X:Score.Lane.OFFX,time),score.at(right?Score.Lane.Y:Score.Lane.OFFY,time),
                    score.at(right?Score.Lane.Z:Score.Lane.OFFZ,time));
            var arm=right?st.r:st.l;
            float out=Math.min(1,Math.max(0,(-key[j+2]-4)/5))*w;
            arm.wrist=side*(.17f+.58f*out)*w;
            BlockyArm.solve(shoulder,tip,new Vector3f(side*(.53f+out*.55f+score.at(right?Score.Lane.ELBOW:Score.Lane.LEFT,time)),1,.18f),
                    new Vector3f(0,0,-1),new Vector3f(side,0,0),1,1,arm);
        }
    }
}
