package com.lesha_top1972.basedefense.client.weapon;

import org.joml.Quaternionf;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/** Model pixels from the hip plane at y=12. Angles are authored unwrapped:
 * a draw always goes around the outside of the left hip, never through the wearer. */
final class KatanaMotion {
    private KatanaMotion() {}
    static final float SCALE=1.17f;
    static final float DEG=(float)(Math.PI/180);
    // tick, grip xyz, blade azimuth/elevation/edge, lean/twist/bank, stride,
    // attachment to scabbard, right and left grip weights.
    static final float[] REST={0,5.45f,9.6f,-5.5f,164,12,90, 1,-6,0, .09f,1,0,0};
    static final float[] LOAD={0,4,7,-8,146,18,90, 22,-48,-9,.43f,1,1,0};
    static final float[] OPEN={0,4,6,-7,99,-6,25, 12,-39,-5,.36f,0,1,1};
    static final float[] BLOCK={0,-3,4,-8,68,-21,82, 9,10,5,.27f,0,1,1};
    static final float[] GUARD={0,-1,7,-7,9,-39,-65, 6,-13,0,.19f,0,1,1};
    private static float[] at(float tick,float[] pose) {
        float[] k=pose.clone(); k[0]=tick; return k;
    }
    private static final float[][] RETURN={
        at(0,GUARD),
        {3,2,6,-8,55,-15,12, 8,-20,-3,.18f,0,1,.2f},
        {6,3,7,-10,112,9,77, 16,-44,-7,.15f,0,1,0},
        {8,4,7,-9,140,18,90, 20,-49,-8,.12f,.45f,1,0},
        {9,4,7,-8,146,18,90, 22,-48,-9,.13f,.84f,1,0},
        {12,4,7,-8,146,18,90, 22,-48,-9,.12f,.96f,1,0},
        {13.5f,4,7,-8,146,18,90, 22,-48,-9,.1f,1,1,0},
        at(16,REST)
    };
    private static final float[][][] CUTS={
        { // Fast draw across the chest, finishing wide on the right.
            at(0,LOAD),
            {1.42f,4,7,-8,146,18,90, 22,-48,-9,.49f,.94f,1,0},
            {1.95f,4,7,-9,142,13,76, 21,-44,-8,.51f,.49f,1,0},
            {2.8f,2,7,-10,91,5,34, 18,-31,-4,.43f,0,1,0},
            {4,-2,5,-12,0,-9,11, 25,-13,5,.58f,0,1,.12f},
            {5.6f,-10,3,-7,-86,-23,9, 15,40,10,.48f,0,1,0},
            {7,-11,3,-4,-105,-26,10, 7,46,7,.31f,0,1,0},
            {9,-6,5,-6,-47,-33,-26, 4,19,3,.24f,0,1,.5f},
            at(12,GUARD)
        },
        { // Load the right shoulder, then cut down to the opposite hip.
            at(0,GUARD),
            {1.4f,-7,-1,-5,-85,-58,-54, -7,40,8,.33f,0,1,1},
            {2.1f,-5,0,-8,-51,-47,-52, 6,13,4,.34f,0,1,1},
            {3,-1,5,-11,0,4,-43, 25,-25,-6,.58f,0,1,1},
            {4.6f,4,10,-6,74,34,-39, 26,-49,-9,.54f,0,1,1},
            {6,5,10,-5,90,26,-34, 16,-45,-6,.38f,0,1,1},
            {9,2,8,-6,43,-12,-45, 9,-25,-3,.26f,0,1,1},
            at(12,GUARD)
        },
        { // Two separate contacts, with a low reload on the second dash.
            at(0,GUARD),
            {1.4f,4,3,-6,88,-18,16, 9,-42,-9,.34f,0,1,1},
            {3,-2,6,-11,0,1,-13, 21,-18,1,.45f,0,1,1},
            {4.8f,-9,9,-6,-84,17,-21, 18,32,9,.32f,0,1,.3f},
            {7,-7,10,-5,-106,24,-6, 14,46,10,.33f,0,1,.5f},
            {9,-5,11,-7,-65,31,46, 28,17,11,.56f,0,1,1},
            {11,-1,5,-12,0,-9,48, 19,-22,-3,.61f,0,1,1},
            {13,2,-2,-9,51,-54,43, 3,-21,-6,.38f,0,1,1},
            {15,3,-3,-9,57,-59,30, 2,-18,-5,.32f,0,1,1},
            {19,2,1,-7,46,-58,-18, 1,-30,-4,.26f,0,1,1},
            at(26,GUARD)
        },
        { // Issen: draw, carry the cut, flick at the delayed burst, seat the blade.
            at(0,LOAD),
            {1,3,8,-11,121,6,30, 31,-38,-9,.56f,0,1,0},
            {2,-3,6,-13,0,-4,4, 33,-19,4,.6f,0,1,0},
            {3.8f,-12,4,-7,-99,-12,6, 25,42,12,.46f,0,1,0},
            {6,-12,5,-3,-121,-16,6, 17,55,9,.49f,0,1,0},
            {11,-11,5,-3,-117,-19,4, 14,50,8,.43f,0,1,0},
            {12.8f,-8,1,-6,-65,-45,-46, 3,29,7,.26f,0,1,0},
            {14,-6,8,-9,-38,22,-85, 16,4,0,.34f,0,1,0},
            {16,-6,9,-8,-19,31,-78, 13,1,0,.29f,0,1,0},
            at(19,GUARD)
        }
    };
    static float clamp(float x) { return Math.max(0,Math.min(1,x)); }
    static float smooth(float x) { x=clamp(x); return x*x*(3-2*x); }
    static void blend(float[] dst,float[] target,float w) {
        for(int i=1;i<dst.length;i++) dst[i]+=(target[i]-dst[i])*w;
    }
    private static float[] sample(float[][] keys,float t) {
        int i=1;
        while(i<keys.length && keys[i][0]<t) i++;
        if(i==keys.length) return keys[i-1].clone();
        float[] a=keys[i-1], b=keys[i], v=a.clone();
        float u=clamp((t-a[0])/(b[0]-a[0]));
        // Preserve momentum through intermediate keys, settle at extrema.
        for(int j=1;j<v.length;j++) {
            float d=b[j]-a[j];
            float before=i>1?a[j]-keys[i-2][j]:0;
            float after=i+1<keys.length?keys[i+1][j]-b[j]:0;
            float m0=before*d>0?2*before*d/(before+d):0;
            float m1=after*d>0?2*after*d/(after+d):0;
            v[j]+=d*smooth(u)+u*(1-u)*((1-u)*m0-u*m1);
        }
        return v;
    }
    static float[] clip(int index,float t) {
        if(index<0 || index>=CUTS.length) return REST.clone();
        return sequence(index,t,returnAt(index));
    }

    static float returnAt(int index) {
        return index==3 ? 25 : index==2 ? 50 : 36.4f;
    }

    static float[] sequence(int index,float t,float back) {
        if(t>=back) return sample(RETURN,t-back);
        return index<0 || index>=CUTS.length ? GUARD.clone() : sample(CUTS[index],t);
    }

    // A supported step overrides the walking cycle only between load and recovery.
    static float plant(int index,float t) {
        float end=switch(index) {case 0,1 -> 10; case 2 -> 21; case 3 -> 18; default -> 0;};
        return smooth(t/1.45f)*(1-smooth((t-end+4)/4));
    }

    // Keep the support through a combo boundary, even when the walk cycle
    // happens to be on the opposite foot at the next input.
    static float support(int index,float age,float incoming) {
        float carry=incoming*(1-smooth(age/2.1f));
        float planted=plant(index,age);
        return planted+(1-planted)*carry;
    }

    record Step(float angle,float roll,float drop,float gait) {}

    static Step step(float authored,float support,float speed,float grip,boolean crouching) {
        float walk=1-smooth(speed/.68f);
        float guard=grip*walk;
        float weight=guard+(1-guard)*support;
        // Both boots share the same floor. No additive walk kick on top of a lunge.
        float angle=(.073f+.46f*authored)*weight;
        float roll=(.036f+.085f*authored)*weight;
        if(crouching) {
            angle*=.58f;
            roll*=.65f;
        }
        float drop=12*(1-(float)(Math.cos(angle)*Math.cos(roll)));
        return new Step(angle,roll,drop,1-support);
    }

    static float pulse(float t,float start,float peak,float end) {
        return smooth((t-start)/(peak-start))*(1-smooth((t-peak)/(end-peak)));
    }

    // Separate time channels for the blade, shoulder follow-through and scabbard.
    static float[] perform(int index,float t,float back,float[] entry,float charge,float block,
                           float impact,float recoil,float weight) {
        float[] v=sequence(index,t,back);
        if(index==0 && entry!=null && entry[11]<.5f && t<2.8f)
            blend(v,OPEN,1-smooth((t-1.5f)/1.3f));
        if(entry!=null && t<1.3f && index!=3) blend(v,entry,1-smooth(t/1.3f));
        if(index>=0 && t<back) {
            float[] lag=sequence(index,Math.max(0,t-.47f),back);
            float w=.26f*plant(index,t);
            v[9]+=(lag[9]-v[9])*w;
            v[7]+=weight*plant(index,t);
            v[3]+=impact*.56f;
            v[5]+=impact*3;
        }
        blend(v,LOAD,smooth(charge));
        blend(v,BLOCK,smooth(block));
        v[3]+=recoil*block*1.25f;
        v[5]-=recoil*block*11;
        v[7]-=recoil*block*5;
        return v;
    }
    static Quaternionf direction(float yaw,float elevation,float edge) {
        return new Quaternionf().rotationY(-yaw*DEG).rotateX((elevation-90)*DEG).rotateY(edge*DEG);
    }

    record Rig(Matrix3f torso, Vector3f neck, Vector3f right, Vector3f left, Vector3f handR, Vector3f handL,
               Vector3f sword, Quaternionf rotation, Vector3f saya, Quaternionf sheath) {}

    static Rig solve(float[] v,float hipY,float hipZ,float lean,float twist,float bank,float stride,float armor,float sway) {
        return solve(v,hipY,hipZ,lean,twist,bank,stride,armor,sway,0);
    }

    static Rig solve(float[] v,float hipY,float hipZ,float lean,float twist,float bank,float stride,float armor,float sway,float opening) {
        Vector3f saya=new Vector3f(), sword=new Vector3f();
        Quaternionf sheath=new Quaternionf(), rotation=new Quaternionf();
        Matrix3f torso=new Matrix3f().rotateZ(bank).rotateY(twist).rotateX(lean);
        Vector3f base=new Vector3f(0,hipY-12,hipZ);
        Vector3f neck=torso.transform(new Vector3f(0,-12,0)).add(0,hipY,hipZ);
        Vector3f right=torso.transform(new Vector3f(-6,2,0)).add(neck);
        Vector3f left=torso.transform(new Vector3f(6,2,0)).add(neck);
        // Mount the scabbard on the belt, independently of the hands and shoulders.
        float draw=v[12]*smooth((-v[8]-15)/28)*smooth((v[4]-90)/45);
        saya.set(base).add(5.45f+armor-2.28f*draw+.9f*smooth((lean-.23f)/.29f)*(1-draw),9.6f+.19f*sway-2.15f*draw,-5.5f-2.18f*draw);
        sheath.set(KatanaMotion.direction(164-18*draw,12+7*draw+3*sway-4*stride,90));
        Vector3f axis=sheath.transform(new Vector3f(0,1,0));
        // Pull the mouth away along the blade, keeping the two axes aligned
        // until the final part of the draw. The left palm stays on the collar.
        float slide=.27f*opening*v[11]+smooth((1-v[11])/.22f)*smooth((v[11]-.3f)/.42f)*draw;
        saya.fma(1.12f*slide,axis);
        Vector3f collar=new Vector3f(saya).fma(4.6f,axis);
        Vector3f grip=sword.set(base).add(v[1],v[2],v[3]).lerp(saya,v[11]);
        grip.fma(-1.95f*slide,axis);
        rotation.set(KatanaMotion.direction(v[4],v[5],v[6])).slerp(sheath,smooth((v[11]-.78f)/.22f));
        Vector3f blade=rotation.transform(new Vector3f(0,1,0));
        Vector3f spacing=new Vector3f(blade).mul(3.65f);
        // Fit a single rigid handle inside the reach of both arms. Never move a seated sword.
        for(int i=0;i<5;i++) {
            limit(grip,right,(1-v[11])*smooth((v[12]-.55f)/.45f));
            limit(grip,new Vector3f(left).add(spacing),smooth((v[13]-.55f)/.45f)*(1-v[11]));
        }
        Vector3f handR=new Vector3f(right).add(-.8f,8.1f,-2.2f-3*sway).lerp(grip,v[12]);
        handR.z-=12*v[12]*(1-v[12]);
        Vector3f handL=collar.lerp(new Vector3f(grip).sub(spacing),v[13]);
        return new Rig(torso,neck,right,left,handR,handL,sword,rotation,saya,sheath);
    }

    private static void limit(Vector3f p,Vector3f center,float weight) {
        float d=center.distance(p);
        if(d>8.48f) p.lerp(center,(1-8.48f/d)*weight);
    }

}
