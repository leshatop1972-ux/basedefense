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
        {GUARD, // Sink left and rip the edge up past the opposite shoulder.
         {1.8f,-19,18,-10,-2,6,-6, 100,-16,10,12,-48,.88f,0},
         {2.7f,-11,22,-8,-1,7,-6, 102,-20,10,10,-54,1.07f,.3f},
         {4,87,14,2,3.8f,4,-6, 87,0,9,4,-36,1.19f,1},
         {5.6f,136,-5,10,1,2,-8, 89,36,8,7,-22,.73f,1.5f},
         {7,114,-3,6,-1,3,-7.8f, 86,30,8,9,0,.59f,.7f},
         {10,56,6,0,-1,5,-6, 83,9,10,11,14,.33f,0},
         end(13)},
        {GUARD, // Gather the shaft close through the blind side, open out on contact.
         {1.6f,78,9,8,-1,4,-7.7f, 88,21,9,12,-25,.66f,.6f},
         {3,34,19,12,-2,6,-6, 101,8,11,13,-75,.42f,1.7f},
         {4,56,16,6,0,5,-6, 98,3,11,8,-89,.73f,1.2f},
         {5,124,11,0,3,4,-6.5f, 84,0,9,4,-93,1.08f,.9f},
         {6.5f,149,16,-12,2,6,-6, 78,-14,9,6,-111,1.18f,.4f},
         {8,113,19,-8,-1,6,-6, 78,-12,10,10,-91,.97f,0},
         {11,62,4,4,-2,4,-6, 94,12,10,11,-13,.4f,0},
         end(14)},
        {GUARD, // Palm roll, high catch, then drive down through the line.
         {1.6f,26,19,-8,-1,5,-6, 94,-9,9,15,0,1.1f,0},
         {2.6f,7,0,0,0,1,-7.9f, 90,0,6,21,2,.44f,1},
         {5.8f,7,0,0,0,1,-7.9f, 90,0,6,21,2,.35f,1},
         {7,35,-12,-8,-1,2,-7.9f, 90,45,7,11,26,.48f,1.6f},
         {7.7f,49,-9,-7,0,2,-8, 90,49,7,9,21,.55f,1.3f},
         {9,86,21,1,4.5f,4,-5, 86,0,8,3,0,1.31f,1.4f},
         {10.4f,103,24,6,3,6,-6, 80,-17,9,5,-12,1.34f,.4f},
         {12,107,21,5,2,6,-6, 80,-14,9,6,-18,1.24f,.1f},
         {16,65,11,2,-2,5,-6, 87,4,11,11,17,.67f,0},
         end(21)}
    };
    // Unwrapped model-space yaw. Finish the turn before buffered input can take over.
    static float turn(int stage,float t){
        return stage==1?360*smooth((t-.35f)/5.9f):0;
    }
    static float lift(int stage,float t){
        return stage==2?.86f*pulse(t,1.65f,5.85f,9):0;
    }
    static float release(int stage,float t){
        return stage==2?smooth((t-1.65f)/.95f)*(1-smooth((t-5.8f)/1.1f)):0;
    }
    private static float[] end(int tick){var v=GUARD.clone();v[0]=tick;return v;}
    static float weight(int stage,float t){
        return stage<0?0:smooth(t/2)*smooth((beat(stage).length()-t)/5);
    }
    static float[] pose(int stage,float t,float[] entry,float speed,float cycle,float sprint,float aim){
        float w=weight(stage,t);
        float[] v=stage<0?GUARD.clone():sample(MOVES[stage],t);
        if(entry!=null && stage>=0)blend(v,entry,1-smooth(t/1.65f));
        float move=(1-w)*Math.min(1,speed);
        float wave=(float)Math.sin(cycle);
        v[1]+=wave*move*5;
        v[2]+=move*(4+6*sprint);
        v[5]+=move*(float)Math.cos(cycle*2)*.55f;
        v[7]+=move*(13*sprint+wave*4);
        v[8]+=move*(wave*4-10*sprint)-aim*(.26f+.74f*w)*(stage<0?1:.34f+.66f*pulse(t,beat(stage).hit()-1.6f,beat(stage).hit(),beat(stage).hit()+1.6f));
        v[8]*=1-release(stage,t);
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
        float free=release(stage,time);
        if(free<=0)return r;
        float spin=time>2.6f && time<5.8f?-360*smooth((time-2.6f)/3.2f):0;
        return flourish(r,free,spin,v[10]);
    }
    private static void limit(Vector3f p,Vector3f center){
        float d=p.distance(center);
        if(d>9.1f)p.lerp(center,1-9.1f/d);
    }
}
