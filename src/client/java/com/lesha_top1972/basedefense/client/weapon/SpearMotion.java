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
        {GUARD, // Chamber against the rear hip, feed the shaft through the guide hand and recover.
         {1.4f,72,5,-3,-2,5,-6.6f, 80,5,11,12,2,.52f,0},
         {2.2f,83,4,-2,-3,4,-6.6f, 83,0,11,14,0,.68f,.15f},
         {2.7f,84,6,-1,-2.6f,4,-6.4f, 84,0,11,13,0,.77f,.3f},
         {4,89,17,0,4.7f,3,-5.2f, 89,0,8,2.4f,-7,1.21f,1.1f},
         {4.85f,89,18,0,4.5f,3,-5.3f, 89,0,8,2.5f,-7,1.2f,1.15f},
         {5.9f,84,11,1,.4f,4,-6, 84,0,10,8,-2,.91f,.7f},
         {7,75,6,3,-2,5,-6.3f, 83,11,11,11,6,.62f,.25f},
         {10,53,4,2,-1,6,-6, 81,17,10,10,8,.39f,0},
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
        {GUARD, // Load low across the hips, lift with both hands and drive down in one arc.
         {1.65f,49,19,-9,-2,6,-6, 98,-14,11,13,0,1.13f,0},
         {2.6f,16,16,-10,-2,6,-6, 100,-11,11,13,5,.93f,.4f},
         {4.4f,-8,0,-6,-1,4,-7.6f, 94,19,10,12,13,.53f,1},
         {5.9f,16,-10,-8,-1,2,-8, 90,41,8,11,21,.36f,1.3f},
         {7,35,-12,-8,-1,2,-7.9f, 90,45,7,11,26,.48f,1.6f},
         {7.7f,49,-9,-7,0,2,-8, 90,49,7,9,21,.55f,1.3f},
         {9,86,21,1,4.5f,4,-5, 86,0,8,3,0,1.31f,1.4f},
         {10.4f,103,24,6,3,6,-6, 80,-17,9,5,-12,1.34f,.4f},
         {12,107,21,5,2,6,-6, 80,-14,9,6,-18,1.24f,.1f},
         {16,65,11,2,-2,5,-6, 87,4,11,11,17,.67f,0},
         end(21)},
        {GUARD, // Reverse diagonal: raise the point behind the shoulder, cut across to the low side.
         {1.65f,105,-6,8,-1,3,-7.8f, 86,30,8,11,25,.42f,.5f},
         {2.55f,148,-9,9,0,2,-8, 90,44,7,10,38,.57f,1.25f},
         {3.28f,140,4,6,1,2,-7.8f, 87,30,8,7,56,.73f,1},
         {4,87,17,-2,4,4,-5.9f, 87,0,8,3.5f,62,1.14f,.55f},
         {5.35f,2,23,-12,2,6,-6, 98,-18,10,7,77,1.16f,.25f},
         {7,-9,17,-9,0,6,-6, 99,-11,11,11,72,.82f,0},
         {9.7f,24,4,3,-2,5,-6, 92,13,10,12,30,.46f,0},
         end(13)},
        {GUARD, // Backspin on the opposite foot, skim the floor and lift through the target.
         {1.6f,9,18,-8,-1,6,-6, 96,-13,10,12,60,.91f,.2f},
         {2.95f,107,11,-7,-2,5,-6, 78,-5,9,14,78,.3f,1.3f},
         {4,93,21,-6,1,6,-6, 81,-17,10,9,74,.96f,1.1f},
         {5,46,15,0,3.4f,4,-6, 86,0,9,4,53,1.19f,.82f},
         {6.42f,-17,-3,7,1,3,-8, 91,33,8,7,38,.7f,1.55f},
         {8,1,-6,5,-1,3,-8, 92,36,8,10,30,.54f,1.1f},
         {11,57,9,-2,0,6,-6, 86,6,11,11,14,.59f,0},
         end(14)},
        {GUARD, // Coil in the air, then slide down to the butt and extend through the landing.
         {1.6f,17,12,8,-2,4,-7, 95,16,9,13,17,.98f,0},
         {2.55f,42,20,12,-2,6,-6, 95,-10,11,15,-20,1.19f,.24f},
         {4.4f,94,3,8,-2,4,-7, 83,14,10,15,-45,.31f,1.4f},
         {5.9f,119,-9,-9,-1,3,-8, 90,27,8,16,-73,.3f,1.65f},
         {7.36f,53,11,-11,-3,5,-6, 92,8,10,14,-56,.58f,1.35f},
         {8,61,17,-7,-1,5,-6, 83,4,10,10,-37,.91f,1.2f},
         {9,86,23,0,5,4,-5, 86,0,8,1.7f,-9,1.38f,1.6f},
         {10,89,24,2,5,4,-5, 89,0,8,1.7f,14,1.38f,1.45f},
         {11.8f,84,18,4,3,5,-6, 92,3,9,5,25,1.1f,1},
         {13.9f,33,9,8,-2,6,-6, 98,-12,11,13,60,.76f,.25f},
         {16,13,2,-4,-1,4,-7, 89,23,9,11,14,.43f,0},
         end(21)},
        {GUARD, // Leave the overhead strike on the far hip. Sweep below the guard, stand up through it.
         {2,103,18,10,-2,6,-6, 82,-11,10,12,29,.85f,.24f},
         {3.8f,151,23,13,-1,6,-6, 79,-14,11,12,65,1.24f,.36f},
         {5.3f,161,25,11,0,6,-6, 82,-14,10,10,81,1.32f,.74f},
         {6.25f,134,20,6,2,5,-6, 85,-8,9,6,74,1.25f,1.08f},
         {7,87,13,0,4,4,-5.8f, 87,0,8,3,61,1.07f,1.24f},
         {8.3f,30,2,-9,2,3,-7, 94,25,9,5,43,.72f,1.45f},
         {9.8f,4,-8,-12,0,2,-8, 95,43,8,8,30,.47f,1.28f},
         {12,19,-3,-6,-1,3,-8, 90,35,9,11,22,.52f,.59f},
         {15.4f,51,10,3,-1,6,-6, 82,6,10,12,6,.61f,0},
         end(19)},
        {GUARD, // Drop into a long fencing guard. Wind the point in a tightening cone before the drive.
         {2.2f,27,3,-5,-1,3,-7, 94,28,9,11,12,.63f,.26f},
         {4.4f,60,17,-11,-2,6,-6, 98,-9,11,14,-31,1.06f,.13f},
         {6.5f,100,15,-6,-3,5,-6, 84,-7,11,16,-62,1.21f,.05f},
         {8.4f,107,4,2,-3,4,-6, 83,8,10,16,-83,.89f,.38f},
         {9.55f,89,3,2,-3,4,-6.5f, 89,1,10,15,-94,.82f,.74f},
         {10.4f,87,13,0,1,4,-6, 87,0,9,8,-109,1.13f,1.42f},
         {11,88,24,0,5,4,-5, 88,0,8,1.7f,-122,1.39f,1.72f},
         {12.8f,89,26,2,5,4,-5, 89,0,8,1.7f,-132,1.4f,1.55f},
         {15.3f,86,21,4,4,4,-5.5f, 86,3,9,4,-99,1.29f,.97f},
         {19,70,10,6,-2,5,-6, 80,15,11,12,-34,.73f,.42f},
         {22.5f,37,4,-2,-1,6,-6, 77,26,10,11,10,.4f,0},
         end(26)},
        {GUARD, // Regrip after the one-hand lunge. Lead with the elbow then scythe across at shoulder height.
         {2,21,4,-6,-1,4,-7, 90,18,10,12,-15,.64f,.07f},
         {3.7f,-19,-7,-12,0,2,-8, 94,32,8,10,-42,.54f,.82f},
         {5.15f,-27,-4,-9,1,3,-7, 98,22,9,9,-70,.71f,1.12f},
         {6.15f,19,10,-4,2,4,-6.6f, 97,11,9,6,-81,.97f,1.38f},
         {7,86,17,0,4,4,-5.7f, 86,0,8,3,-90,1.16f,1},
         {8.6f,146,23,9,2,6,-6, 79,-12,10,5,-113,1.29f,.65f},
         {10,162,21,12,0,6,-6, 80,-10,10,8,-121,1.23f,.38f},
         {12,134,15,8,-1,5,-6, 83,-4,11,11,-96,.91f,.14f},
         {16,57,8,2,-2,5,-6, 80,6,10,11,-16,.48f,0},
         end(19)},
        {GUARD, // Spring off the planted front foot. Gather close during the turn, cast over the shoulder.
         {2,119,17,7,-2,6,-6, 83,-8,11,13,-61,.94f,.33f},
         {3.55f,143,24,11,-1,6,-6, 83,-12,11,14,-80,1.31f,.48f},
         {5,91,9,5,-2,4,-7, 87,13,9,14,-64,.54f,1.25f},
         {6.7f,45,-5,-11,-1,3,-8, 92,28,8,13,-32,.34f,1.68f},
         {8.2f,16,-11,-9,-1,2,-8, 94,46,7,11,1,.39f,1.73f},
         {9.4f,34,-9,-6,0,2,-8, 90,51,7,9,22,.56f,1.53f},
         {10.23f,55,3,-3,1,3,-7.3f, 88,33,8,6,32,.95f,1.42f},
         {11,87,22,0,4.7f,4,-5, 87,0,8,2,44,1.33f,1.24f},
         {12.5f,113,28,9,3,6,-6, 82,-15,9,4,56,1.39f,.46f},
         {14.5f,123,25,11,1,6,-6, 80,-13,10,6,66,1.3f,.14f},
         {16.4f,110,19,9,0,6,-6, 82,-9,10,9,52,1.09f,.09f},
         {19,76,12,4,-2,5,-6, 82,2,11,12,25,.72f,0},
         {23,37,5,-1,-1,5,-6, 86,23,10,10,12,.36f,0},
         end(26)}
    };
    // Ease through the exact contact pose, then spend the recovered time on the follow-through.
    // Root, legs and hands use the same local clock. Hit and buffered handoff stay on server time.
    static float clock(int stage,float tick){
        if(stage<0)return tick;
        float d=tick-beat(stage).hit();
        float radius=d<0?2.25f:2.95f;
        float u=Math.abs(d)/radius;
        if(u>=1)return tick;
        return tick-.76f*d*(1-smooth(u));
    }
    // Unwrapped model-space yaw. Finish the turn before buffered input can take over.
    static float framing(int stage,float t){
        if(stage<0)return 0;
        var b=beat(stage);
        float width=stage==0?.18f:stage==7 || stage==9?.76f:stage>=6?.58f:.42f;
        return width*smooth(t/(stage>=6?6:4))*smooth((b.length()-t)/7);
    }
    static float turn(int stage,float t){
        return switch(stage){
            case 1 -> 360*smooth((t-.35f)/5.9f);
            case 4 -> -360*smooth((t-.35f)/5.9f);
            case 5 -> 360*smooth((t-2.45f)/5.7f);
            case 9 -> -360*smooth((t-3.3f)/6.8f);
            default -> 0;
        };
    }
    static float lift(int stage,float t){
        return switch(stage){
            case 2 -> .86f*pulse(t,1.65f,5.85f,9);
            case 4 -> .23f*pulse(t,1.35f,2.95f,4.65f);
            case 5 -> .97f*pulse(t,2.35f,5.6f,9);
            case 8 -> .16f*pulse(t,2.1f,4.4f,6.85f);
            case 9 -> 1.04f*pulse(t,3.45f,7.65f,11);
            default -> 0;
        };
    }
    static float release(int stage,float t){
        if(stage==7)return smooth((t-9.35f)/1.6f)*(1-smooth((t-13)/2.8f));
        if(stage==5)return smooth((t-7.55f)/1.4f)*(1-smooth((t-10)/2.4f));
        return 0;
    }
    private static float[] end(int tick){var v=GUARD.clone();v[0]=tick;return v;}
    static float weight(int stage,float t){
        return stage<0?0:smooth(t/2)*smooth((beat(stage).length()-t)/5);
    }
    static float[] pose(int stage,float t,float[] entry,float speed,float cycle,float sprint,float aim){
        return pose(stage,t,entry,speed,cycle,sprint,aim,weight(stage,t));
    }
    static float[] pose(int stage,float t,float[] entry,float speed,float cycle,float sprint,float aim,float w){
        float[] v=stage<0?GUARD.clone():sample(MOVES[stage],t);
        if(entry!=null && stage>=0)blend(v,entry,1-smooth(t/1.65f));
        float move=(1-w)*Math.min(1,speed);
        float wave=(float)Math.sin(cycle);
        v[1]+=wave*move*5;
        v[2]+=move*(4+6*sprint);
        v[5]+=move*(float)Math.cos(cycle*2)*.55f;
        v[7]+=move*(13*sprint+wave*4);
        float track=1;
        if(stage==0)track=.34f+.66f*smooth(t/2.2f)*(1-smooth((t-5.9f)/2));
        else if(stage>0)track=.34f+.66f*pulse(t,beat(stage).hit()-1.6f,beat(stage).hit(),beat(stage).hit()+1.6f);
        v[8]+=move*(wave*4-10*sprint)-aim*(.26f+.74f*w)*track;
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
        return stage==5 || stage==7 ? drive(r,free,v[10]) : flourish(r,free,0,v[10]);
    }

    static Rig drive(Rig r,float free,float grip){
        Rig pose=flourish(r,free,0,grip);
        // Throw the open arm back for balance on the single-handed drive.
        Vector3f counter=r.chest.transform(new Vector3f(2,4,6.8f)).add(r.left);
        float u=smooth(free);
        Vector3f side=r.chest.transform(new Vector3f(1,0,0));
        pose.lead.set(r.lead).lerp(counter,u).fma(16*u*(1-u),side);
        limit(pose.lead,r.left);
        return pose;
    }
    private static void limit(Vector3f p,Vector3f center){
        float d=p.distance(center);
        if(d>9.1f)p.lerp(center,1-9.1f/d);
    }
}
