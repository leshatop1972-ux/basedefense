package com.lesha_top1972.basedefense.client.weapon;

import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.smooth;

/** Only the approach inherits the previous beat. Leave all contact keys intact. */
final class WeaponTransfer {
    private WeaponTransfer() {}

    // Bring the scabbard to the blade while the supporting foot settles.
    static void draw(float[] pose,float[] from,float t) {
        if(t>=6)return;
        for(int i=1;i<pose.length;i++)
            carry(pose,from,i,t,i==10?3:i>=7 && i<=9?4:6);
    }

    // Move the hips first, then let the weight of the cleaver catch the shoulder.
    static void load(float[] pose,float[] from,float t) {
        if(t>=16)return;
        for(int i=1;i<pose.length;i++)
            carry(pose,from,i,t,i>=10?8:i>=7?12:16);
    }

    // The leading hand slides after the chest starts turning.
    static void sweep(float[] pose,float[] from,float t) {
        if(t>=7)return;
        for(int i=1;i<pose.length;i++)
            carry(pose,from,i,t,i>=12?3:i<=3?5:7);
    }

    private static void carry(float[] pose,float[] from,int i,float t,float length) {
        pose[i]+=(from[i]-pose[i])*(1-smooth(t/length));
    }
}
