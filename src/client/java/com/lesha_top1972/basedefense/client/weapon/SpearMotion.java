package com.lesha_top1972.basedefense.client.weapon;

import org.joml.*;
import java.lang.Math;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;
import static com.lesha_top1972.basedefense.weapon.SpearSequence.beat;

/** Rigid pole, two sliding contacts. Model units are pixels, positive Y points down. */
final class SpearMotion {
    private SpearMotion(){}
    static final float LENGTH=43.2f;
    // time, chest turn / lean / bank, hand centre XYZ in chest space, shaft azimuth relative
    // to the shoulders, elevation, hand spacing, butt behind rear hand, edge roll, stance, heel.
    private static final float[] GUARD={0,44,5,2, 0,6,-5.7f, 77,19,10,10,8,.27f,0};
    private static final float[][][] MOVES={
        {GUARD,
         {2,36,7,4,-2,5,-5.9f, 80,10,10.8f,11,19,.47f,0},
         {3.6f,48,12,5,-2.6f,4,-6, 77,3,11,11,10,.7f,.25f},
         {6,79,13,1,4.3f,4,-4.9f, 79,0,8,4.2f,-6,1,.95f},
         {7,80,14,1,4,4,-5, 80,0,8,4.6f,-8,.99f,.8f},
         {10,67,10,0,1,5,-5.7f, 83,6,10,8,9,.62f,.2f},
         {13,47,6,2,-1,6,-5.6f, 74,14,11,10,12,.4f,0},
         end(16)},
        {GUARD,
         {3,99,5,-7,-1,5,-6, 70,14,9,9,-32,.56f,.25f},
         {5,118,8,-7,-1,4.5f,-6.2f, 63,8,8.5f,9,-67,.68f,.68f},
         {7,85,12,0,2,5,-6, 85,0,10,7,-87,.89f,.85f},
         {9,14,9,7,1,6,-6, 110,-9,9,7,-104,.96f,.21f},
         {11,3,6,6,0,6,-6, 104,-11,9,8,-109,.76f,0},
         {14,25,3,2,-1,6,-5.8f, 89,5,10,10,-36,.51f,0},
         end(18)},
        {GUARD,
         {3,26,6,-3,-1,6,-5.9f, 101,16,10,11,26,.48f,0},
         {6,40,16,5,-3,5,-5.7f, 80,4,10,12,43,.94f,0},
         {7.5f,53,18,7,-3.5f,4,-5.8f, 77,0,11,12,32,1.12f,.3f},
         {9,63,17,5,-1,4,-6, 75,-2,11,9,14,1.03f,1},
         {11,83,17,0,4.7f,4,-4.8f, 83,0,8,3,-8,1.2f,1.4f},
         {12,84,18,0,4.5f,4,-4.9f, 84,0,8,3,-10,1.19f,1.35f},
         {15,80,15,1,4,4,-5, 81,0,8.8f,4,-6,1.07f,1},
         {19,60,8,2,0,5,-6, 83,10,10.5f,9,13,.63f,.16f},
         end(24)}
    };
    private static float[] end(int tick){var v=GUARD.clone();v[0]=tick;return v;}
    static float weight(int stage,float t){
        return stage<0?0:smooth(t/2)*smooth((beat(stage).length()-t)/5);
    }
    static float[] pose(int stage,float t,float[] entry,float speed,float cycle,float sprint,float aim){
        float w=weight(stage,t);
        float[] v=stage<0?GUARD.clone():sample(MOVES[stage],t);
        if(entry!=null && stage>=0)blend(v,entry,1-smooth(t/3));
        float move=(1-w)*Math.min(1,speed);
        float wave=(float)Math.sin(cycle);
        v[1]+=wave*move*5;
        v[2]+=move*(4+6*sprint);
        v[5]+=move*(float)Math.cos(cycle*2)*.55f;
        v[7]+=move*(13*sprint+wave*4);
        v[8]+=move*(wave*4-10*sprint)-aim*(.26f+.74f*w);
        return v;
    }

    record Rig(Matrix3f chest,Vector3f neck,Vector3f right,Vector3f left,Vector3f rear,
               Vector3f lead,Vector3f axis,Quaternionf rotation,Vector3f butt) {
        Vector3f point(float distance){return new Vector3f(butt).fma(distance,axis);}
    }
    static Rig solve(float[] v,float hip,float depth,float armor){
        Matrix3f chest=new Matrix3f().rotateZ(v[3]*DEG).rotateY(v[1]*DEG).rotateX(v[2]*DEG);
        Vector3f neck=chest.transform(new Vector3f(0,-12,0)).add(0,hip,depth);
        Vector3f right=chest.transform(new Vector3f(-6,2,0)).add(neck);
        Vector3f left=chest.transform(new Vector3f(6,2,0)).add(neck);
        Vector3f center=chest.transform(new Vector3f(v[4],v[5],v[6]-armor)).add(neck);
        Quaternionf q=new Quaternionf().rotationY((v[1]-v[7]+90)*DEG)
                .rotateZ((-90-v[8])*DEG).rotateY(v[11]*DEG);
        Vector3f axis=q.transform(new Vector3f(0,1,0));
        // Move the entire shaft to satisfy both arms, never stretch a forearm or bend the shaft.
        float half=v[9]*.5f;

        Vector3f localAxis=chest.transformTranspose(new Vector3f(axis));
        // Bank the blade outward on steep slopes before the rear end can cross the chest.
        float bound=.30f*localAxis.x;
        if(Math.abs(localAxis.z)>bound){
            localAxis.z=Math.copySign(bound,localAxis.z);
            localAxis.normalize();
            Vector3f safe=chest.transform(new Vector3f(localAxis));
            q.premul(new Quaternionf().rotationTo(axis,safe));
            axis.set(safe);
        }
        Vector3f a=new Vector3f(right).fma(half,axis),b=new Vector3f(left).fma(-half,axis);
        Vector3f local=new Vector3f();
        for(int j=0;j<24;j++){
            limit(center,a);limit(center,b);
            chest.transformTranspose(local.set(center).sub(neck));
            float at=(Math.copySign(5.5f,localAxis.z)-local.x)/localAxis.x;
            float depthAtEdge=local.z+localAxis.z*Math.max(-half-v[10],Math.min(LENGTH-half-v[10],at));
            float shift=depthAtEdge+3.65f+armor*.4f;
            if(shift<=.0001f)break;
            center.add(chest.transform(local.set(0,0,-shift)));
        }
        Vector3f rear=new Vector3f(center).fma(-half,axis);
        return new Rig(chest,neck,right,left,rear,new Vector3f(center).fma(half,axis),axis,q,
                new Vector3f(rear).fma(-v[10],axis));
    }
    // The second palm can let go independently. The primary palm stays on the same
    // material point as the pole rotates in a plane in front of the chest.
    static Rig flourish(Rig r,float release,float spinDegrees,float gripFromButt){
        Vector3f free=r.chest.transform(new Vector3f(1.4f,6.8f,-2)).add(r.left);
        Vector3f lead=new Vector3f(r.lead).lerp(free,smooth(release));
        Quaternionf q=new Quaternionf(r.rotation);
        if(spinDegrees!=0){
            var normal=r.chest.transform(new Vector3f(0,0,1));
            q.premul(new Quaternionf().rotationAxis(spinDegrees*DEG,normal));
        }
        Vector3f axis=q.transform(new Vector3f(0,1,0));
        return new Rig(r.chest,r.neck,r.right,r.left,r.rear,lead,axis,q,
                new Vector3f(r.rear).fma(-gripFromButt,axis));
    }

    static Rig perform(float[] v,float hip,float depth,float armor,int stage,float time){
        Rig r=solve(v,hip,depth,armor);
        if(stage!=2 || time<=10 || time>=17)return r;
        return flourish(r,pulse(time,10,13,17),0,v[10]);
    }
    private static void limit(Vector3f p,Vector3f center){
        float d=p.distance(center);
        if(d>9.1f)p.lerp(center,1-9.1f/d);
    }
}
