package com.lesha_top1972.basedefense.client.weapon;

import org.joml.Quaternionf;
import org.joml.Vector3f;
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
        {21,-12,5,-4,-114,-18,-9, 17,62,8,.82f,0,1,0},
        {25,-10,1,-6,-104,-57,-7, 6,73,3,.64f,0,1,0},
        {29,-9,0,-4,-70,-84,-4, 0,84,0,.48f,0,1,0},
        {34,-8,0,-4,0,-2,0, -2,87,0,.36f,0,1,0},
        {41,-6,0,-4,0,0,0, 0,86,0,.37f,0,1,0},
        {45,-5,0,-4,0,0,0, 2,85,0,.40f,0,1,0},
        {46,-4,0,-4,0,0,0, 3,84,0,.48f,0,1,0},
        {49,-4,0,-4,0,0,0, 6,82,1,.55f,0,1,0},
        {53,-4,0,-4,0,0,0, 4,78,0,.42f,0,1,0},
        {58,4,7,-8,146,18,90, 9,12,-3,.33f,1,1,0},
        {62,4,7,-8,146,18,90, 14,-44,-7,.30f,1,1,0},
        {66,5.45f,9.6f,-5.5f,164,12,90,1,-6,0,.09f,1,0,0}
    };
    // Preserve the one-tick crossing. Give the lift, blade travel, catch
    // and recovery independent durations instead of stretching the whole clip.
    static float frame(float tick){
        if(tick<=21)return tick*16/21;
        if(tick<=22)return 16+tick-21;
        if(tick<=45)return 17+(tick-22)*16/23;
        if(tick<=65)return 33+(tick-45)*12/20;
        if(tick<=68)return 45+(tick-65)/3;
        if(tick<=76)return 46+(tick-68)*3/8;
        if(tick<=86)return 49+(tick-76)*4/10;
        return 53+(tick-86)*13/18;
    }
    static float gap(float t){
        float insert=.18f*smooth((t-32)/5)+.49f*smooth((t-37)/7)+.33f*smooth((t-45)/1);
        return 12.5f*(1-insert);
    }
    static float lock(float t){
        return smooth((t-25)/12)*(1-smooth((t-46)/4));
    }
    static float opening(float t){return smooth((t-5)/10)*(1-smooth((t-16)/.7f));}
    static float glance(float t){return smooth((t-19)/10)*(1-smooth((t-53)/10))*.54f;}
    static float[] pose(float t,CutDirection art){
        float[] v=sample(KEYS,t);
        float recoil=art.lift()*pulse(t,17,20,24);
        v[5]-=12*recoil;
        v[7]-=5*recoil;
        v[8]+=5*art.fracture()*pulse(t,17,19,25);
        return v;
    }

    // Distances in model pixels. Once aligned, both objects share a rigid
    // axis. The left palm stays on the scabbard even while it leaves the belt.
    static Rig raise(Rig r,float t){
        if(t<=19 || t>=62){
            r.right().x+=1.58f*pulse(t,1,3,6)+1.1f*pulse(t,58,61.5f,64);
            return r;
        }
        float blend=smooth((t-19)/4)*(1-smooth((t-58)/4));
        float high=smooth((t-22)/7)*(1-smooth((t-53)/6));
        float lift=smooth((t-19)/10);
        float insert=1-gap(t)/12.5f;
        float down=smooth((t-52)/8);
        // Work in a level plane above the helmet, independent of chest lean.
        var plane=new Quaternionf().rotationY((float)Math.atan2(-r.torso().m02(),r.torso().m00()));
        var across=plane.transform(new Vector3f(1,0,0));
        var front=plane.transform(new Vector3f(0,0,-1));
        var center=new Vector3f(r.neck()).add(0,3.7f-14.37f*lift+15.42f*down,0)
                .fma(3.4f*(1-lift)+7.7f*(smooth((t-50)/5)-smooth((t-59)/3)),front);
        float half=9.45f-4.15f*insert;
        float collar=6.4f+4.2f*insert;
        var grip=new Vector3f(center).fma(-half,across);
        var palm=new Vector3f(center).fma(half,across);
        var axis=new Quaternionf(plane).mul(direction(90,0,0));
        var q=new Quaternionf(plane).mul(direction(-75,-48-42*lift,0)).slerp(axis,smooth((t-28)/5));
        var sheath=new Quaternionf(plane).mul(direction(155,46,90)).slerp(axis,smooth((t-25)/8));
        var leftOrigin=new Vector3f(palm).sub(sheath.transform(new Vector3f(0,collar,0)));
        var sword=new Vector3f(r.sword()).lerp(grip,blend);
        var saya=new Vector3f(r.saya()).lerp(leftOrigin,blend);
        var blade=new Quaternionf(r.rotation()).slerp(q,blend);
        var scabbard=new Quaternionf(r.sheath()).slerp(sheath,blend);
        var lhs=scabbard.transform(new Vector3f(0,4.6f+(collar-4.6f)*blend,0)).add(saya);
        var shoulderR=new Vector3f(r.right()).lerp(new Vector3f(r.neck()).fma(-6,across).add(0,-2.98f,0),high);
        var shoulderL=new Vector3f(r.left()).lerp(new Vector3f(r.neck()).fma(6,across).add(0,-2.98f,0),high);
        float reach=3.3f*pulse(t,50,54,58)+1.7f*pulse(t,56,59,62);
        shoulderR.fma(reach,front).add(1.1f*pulse(t,58,61.5f,64),0,0);
        shoulderL.fma(reach,front);
        return new Rig(r.torso(),r.neck(),shoulderR,shoulderL,sword,lhs,sword,blade,saya,scabbard);
    }
}
