package com.lesha_top1972.basedefense.client.weapon;

import org.joml.Matrix3f;
import org.joml.Vector3f;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;
import static com.lesha_top1972.basedefense.weapon.BloodBladesSequence.beat;

/** In model pixels, -Z forward and +Y down. Each wrist has a separate path, cutting
 * plane and elbow flare. The curve is sampled in the same space for mesh and history. */
final class BloodBladesMotion {
    private BloodBladesMotion(){}
    // t, chest yaw/pitch/bank, stance, rear heel, then each hand:
    // offset from shoulder XYZ, azimuth, elevation, cutting plane roll, elbow flare (%).
    private static final float[] REST={0,16,5,2,.22f,0,
            -1,7,-4,-31,-28,17,12,   1,6,-5,42,-20,-24,10};
    private static float[] end(int tick){
        float[] f=REST.clone();f[0]=tick;return f;
    }
    private static final float[][][] CLIPS={
        {REST, // Slip behind the left guard, skim low, peel up over the opposite shoulder.
         {1.6f,25,8,-6,.54f,0, -3,6,-4,-52,-20,24,24, -1,1,-7,15,31,9,18},
         {3,49,19,-13,.98f,0, -5,5,-3,-78,-21,34,43, -2,0,-7,8,28,21,16},
         {4.4f,58,26,-16,1.24f,.2f, -7,4,-2,-98,-9,48,51, -2,2,-7,12,24,26,14},
         {5.1f,53,28,-14,1.28f,.5f, -7,4,-3,-86,-12,45,48, 0,3,-7,29,16,12,22},
         {6,23,22,-8,1.2f,.9f, -5,4,-6,-51,-13,43,34, 3,4,-5,61,7,-17,33},
         {7,-26,15,0,1.18f,1.2f, 2,1,-8.4f,-26,20,51,16, 4,6,-1,83,-16,-27,42},
         {8.35f,-58,1,12,.82f,1.55f, 4,-3,-7.5f,42,43,65,29, 4,6,-3,80,-17,-33,43},
         {9.3f,-64,-6,14,.61f,1.33f, 4,-4,-7,55,57,74,46, 5,4,-4,78,-8,-29,36},
         {11,-53,-4,10,.55f,.7f, 3,-3,-7,39,48,47,38, 4,2,-5,65,15,-9,27},
         {13,-38,4,6,.65f,.3f, 1,0,-7,7,26,24,22, 4,3,-5,66,10,-13,24},
         {15,-11,10,1,.59f,0, -2,4,-6,-19,2,20,16, 2,6,-4,54,-14,-21,18},
         {17.5f,13,7,1,.32f,0, -2,6,-4,-38,-19,19,14, 1,6,-5,46,-18,-24,12},
         end(20)},
        {REST, // Scissor guard opens into an overhead left chop. Finish below the belt.
         {1.6f,-40,-3,11,.52f,.5f, 2,1,-7,19,26,32,26, 5,-2,-5,71,38,-39,35},
         {3.1f,-57,-9,17,.62f,.3f, -2,3,-6,-47,5,8,32, 4,-6,-4,87,58,-56,49},
         {4.4f,-61,-12,19,.68f,.6f, -4,3,-5,-64,3,14,44, 2,-8,-3,101,64,-61,52},
         {5.45f,-44,-5,14,.79f,1, -6,4,-3,-83,-7,19,46, 4,-6,-5,71,52,-58,37},
         {6.35f,-12,6,6,.95f,1.2f, -5,5,-2,-85,-15,12,39, 2,-3,-8,39,32,-54,26},
         {7,26,16,0,1.13f,1.25f, -4,6,-1,-82,-19,29,37, -2,1,-8.4f,26,21,-51,16},
         {8.45f,59,23,-10,1.31f,.7f, -5,2,-4,-81,8,32,44, -5,4,-6,-46,-19,-67,28},
         {9.7f,67,30,-16,1.35f,.35f, -6,0,-4,-91,16,44,47, -5,5,-5,-66,-24,-76,38},
         {11,57,26,-13,1.23f,.14f, -5,2,-5,-74,7,38,36, -4,5,-6,-41,-17,-57,31},
         {13,37,17,-6,.9f,.1f, -3,5,-4,-54,-16,24,23, -3,5,-5,-14,-16,-48,17},
         {16,23,9,1,.48f,0, -1,7,-3,-38,-25,17,12, 1,6,-5,35,-23,-32,11},
         {18,14,4,3,.29f,0, -1,7,-4,-28,-23,17,12, 2,6,-5,49,-15,-24,10},
         end(21)},
        {REST, // Drop into a runner's coil. Lead with the hips and open both arms in flight.
         {2,54,24,-12,1.13f,.1f, -4,4,-5,-68,-7,44,36, -3,4,-6,-18,-11,-48,28},
         {3.8f,68,31,-15,1.35f,.2f, -6,3,-4,-89,3,62,48, -4,3,-6,-34,-15,-62,38},
         {5.1f,58,25,-11,1.22f,.4f, -5,4,-4,-72,-9,67,43, -3,3,-6,-23,-9,-56,32},
         {6.2f,37,17,-4,.82f,1, -2,4,-6,-38,-12,72,26, -1,4,-6,19,-12,-61,21},
         {7.5f,19,12,6,.39f,1.8f, 2,2,-6,12,9,76,16, -2,5,-6,-4,-14,-68,16},
         {8.7f,4,17,10,.67f,1.25f, -6,2,-5,-63,8,83,37, 4,4,-4,54,4,-76,39},
         {10,-33,14,1,1.04f,.85f, 0,2,-8.9f,42,19,91,18, 6,1,-5,83,10,-86,45},
         {11.2f,-57,12,-8,1.09f,.95f, 6,2,-6,64,-7,102,33, 5,3,-4,82,6,-72,42},
         {12.8f,-69,7,-15,.86f,.65f, 5,3,-6,65,-11,87,38, 1,4,-7,21,4,-50,23},
         {14,-62,13,-11,.97f,.4f, 3,5,-6,41,-19,67,26, 2,2,-7,28,24,-37,28},
         {16,-31,18,-6,.81f,0, 1,5,-6,5,-8,48,13, 3,1,-6,44,29,-35,29},
         {19,6,8,1,.51f,0, -1,6,-5,-20,-20,15,11, 2,4,-5,45,4,-20,16},
         {22,21,5,3,.32f,0, -2,6,-4,-41,-26,14,15, 2,6,-4,53,-23,-28,15},
         end(25)},
        {REST, // Cross, compress, burst open, hang and close in two opposing planes.
         {2,-22,17,-9,.91f,0, 2,3,-6,21,5,23,21, -2,3,-6,-11,-9,-34,23},
         {4,-9,26,-6,1.21f,0, 4,1,-6,31,18,31,29, -4,5,-6,-30,-19,-28,29},
         {6,8,32,1,1.39f,.1f, 4,-1,-7,48,24,46,39, -4,5,-7,-48,-25,-32,37},
         {7.4f,13,29,5,1.32f,.4f, 3,0,-7,31,15,41,33, -3,5,-7,-28,-19,-28,34},
         {8.7f,18,8,9,.6f,1.3f, -5,1,-5,-56,22,32,39, 5,3,-4,66,-17,-23,41},
         {10,24,-11,15,.36f,1.8f, -7,-3,-4,-95,43,38,53, 7,3,-4,94,-21,-46,51},
         {11.2f,22,-13,13,.32f,1.8f, -6,-5,-4,-89,49,42,51, 7,3,-4,88,-23,-52,47},
         {12,11,-5,7,.47f,1.5f, -5,-4,-5,-63,38,44,34, 6,3,-5,67,-19,-44,32},
         {13,0,16,0,1.24f,1.15f, 2,-1,-8.4f,13,10,46,16, -2,3,-8,-13,30,-46,17},
         {14.55f,-12,29,-9,1.37f,.7f, 4,5,-6,53,-16,61,28, -4,-1,-7,-53,24,-52,33},
         {16,-17,32,-12,1.38f,.3f, 5,5,-6,62,-16,65,37, -5,-2,-7,-61,31,-54,39},
         {18,-15,27,-9,1.29f,.1f, 4,5,-6,52,-14,52,31, -5,0,-6,-45,27,-42,32},
         {20,-8,21,-6,1.11f,0, 2,6,-6,23,-18,38,23, -3,1,-7,-29,16,-38,19},
         {22,1,11,-4,.81f,0, -3,5,-6,-42,-19,28,24, 4,4,-6,57,-13,-20,23},
         {25,23,6,3,.47f,0, -4,6,-4,-66,-28,20,31, 4,5,-4,68,-23,-19,29},
         {28,19,4,2,.29f,0, -2,7,-4,-41,-29,17,19, 2,6,-4,52,-22,-24,15},
         end(31)}
    };

    static float weight(int stage,float t){
        return stage<0?0:smooth(t/1.65f)*smooth((beat(stage).length()-t)/5);
    }
    static float clock(int stage,float t){
        if(stage<0)return t;
        float d=t-beat(stage).hit();
        return t-.71f*d*(1-smooth(Math.abs(d)/(d<0?2:2.9f)));
    }
    static float turn(int stage,float t){
        return switch(stage){
            case 0 -> 22*pulse(t,0,4,7)-17*pulse(t,7,9,11);
            case 1 -> -27*pulse(t,0,4,7)+24*pulse(t,7,9.6f,11);
            case 2 -> -360*smooth((t-4.65f)/7.1f);
            case 3 -> 31*pulse(t,0,8,13)-19*pulse(t,13,16,22);
            default -> 0;
        };
    }
    static float lift(int stage,float t){
        return switch(stage){
            case 2 -> .46f*pulse(t,5.7f,7.8f,9.95f);
            case 3 -> .95f*pulse(t,7,10.65f,13);
            default -> 0;
        };
    }
    static float[] keys(int stage,float t,float[] entry){
        if(stage<0)return REST.clone();
        var clip=CLIPS[stage];
        if(entry==null || t>=clip[2][0])return sample(clip,t);
        var start=entry.clone();
        start[0]=0;
        return sample(new float[][]{start,clip[1],clip[2],clip[3]},t);
    }
    static float plant(int stage,float t,float w,float speed,boolean grounded){
        if(!grounded)return 0;
        // Preserve the player's walk cycle while strafing, but tuck both knees during the leap.
        float airborne=smooth(lift(stage,t)/.24f);
        return w*(1-.52f*smooth(speed/.75f)*(1-airborne));
    }
    static void locomotion(float[] v,float movement,float cycle,float sprint,float aim,float weight){
        float walk=(1-weight)*movement;
        float swing=walk*(float)Math.sin(cycle);
        v[1]+=6*swing;
        v[2]+=walk*(3+6*sprint);
        v[7]+=.5f*swing;
        v[14]-=.5f*swing;
        v[8]+=2*swing;
        v[15]-=2*swing;
        v[10]-=aim*(.13f+.87f*weight);
        v[17]-=aim*(.13f+.87f*weight);
    }
    // History is in world space. Moving the player or turning the mouse after the cut
    // must not drag the old edge through space. Discard history across a teleport.
    record Root(double x,double y,double z,float yaw){
        Root mix(Root next,float f){
            double angle=Math.IEEEremainder(next.yaw-yaw,360);
            return new Root(x+(next.x-x)*f,y+(next.y-y)*f,z+(next.z-z)*f,yaw+(float)angle*f);
        }
        Vector3f inFrame(Root now,float turn){
            float a=now.yaw*DEG;
            float dx=(float)(x-now.x)*16,dz=(float)(z-now.z)*16;
            return new Vector3f((float)(dx*Math.cos(a)+dz*Math.sin(a)),(float)(now.y-y)*16,
                    (float)(dx*Math.sin(a)-dz*Math.cos(a))).rotateY(-turn*DEG);
        }
    }
    static final class History {
        private final Root[] buffer=new Root[7];
        private int size;
        void push(Root next){
            if(size>0){
                double dx=next.x-buffer[0].x,dy=next.y-buffer[0].y,dz=next.z-buffer[0].z;
                if(dx*dx+dy*dy+dz*dz>2.25)size=0;
            }
            size=Math.min(buffer.length,size+1);
            System.arraycopy(buffer,0,buffer,1,size-1);
            buffer[0]=next;
        }
        Root sample(float ago){
            if(size==0)return new Root(0,0,0,0);
            float age=Math.max(0,Math.min(ago,size-1));
            int at=(int)age;
            return at==size-1?buffer[at]:buffer[at].mix(buffer[at+1],age-at);
        }
    }
    record Blade(Vector3f hand,Vector3f axis,Vector3f edge,Vector3f normal,float length){
        Vector3f point(float u,float lateral,float depth){
            return new Vector3f(hand).fma(length*u,axis).fma(lateral,edge).fma(depth,normal);
        }
        Vector3f tip(){return point(1,0,0);}
    }
    record Rig(Matrix3f chest,Vector3f neck,Vector3f right,Vector3f left,Blade main,Blade off){}
    static Rig solve(float[] v,float hip,float depth,float armor){
        var chest=new Matrix3f().rotateZ(v[3]*DEG).rotateY(v[1]*DEG).rotateX(v[2]*DEG);
        var neck=chest.transform(new Vector3f(0,-12,0)).add(0,hip,depth);
        var right=chest.transform(new Vector3f(-6,2,0)).add(neck);
        var left=chest.transform(new Vector3f(6,2,0)).add(neck);
        return new Rig(chest,neck,right,left,blade(chest,right,v,6,armor),blade(chest,left,v,13,armor));
    }
    private static Blade blade(Matrix3f chest,Vector3f shoulder,float[] v,int i,float armor){
        Vector3f offset=new Vector3f(v[i],v[i+1],v[i+2]-armor);
        if(offset.lengthSquared()>9.05f*9.05f)offset.normalize(9.05f);
        var hand=chest.transform(offset).add(shoulder);
        float az=v[i+3]*DEG,elev=Math.max(-43,Math.min(70,v[i+4]))*DEG;
        var aim=new Matrix3f().rotateY(-az).rotateX(-elev).rotateZ(v[i+5]*DEG);
        var axis=chest.transform(aim.transform(new Vector3f(0,0,-1)));
        var edge=chest.transform(aim.transform(new Vector3f(1,0,0)));
        // Rotate the entire rigid blade clear of the floor, preserving the bevel.
        float length=26;
        float limit=(23-hand.y)/length;
        if(axis.y>limit){
            var raised=new Vector3f(axis.x,0,axis.z);
            if(raised.lengthSquared()<1e-6f)raised.set(0,0,-1);
            raised.normalize((float)Math.sqrt(1-limit*limit)).y=limit;
            new org.joml.Quaternionf().rotationTo(axis,raised).transform(edge);
            axis=raised;
        }
        return new Blade(hand,axis,edge,new Vector3f(axis).cross(edge),length);
    }
}
