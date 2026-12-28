package com.lesha_top1972.basedefense.client.weapon;

import org.joml.Matrix3f;
import org.joml.Vector3f;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;
import static com.lesha_top1972.basedefense.weapon.BloodBladesSequence.beat;

/** In model pixels, -Z forward and +Y down. Each wrist has a separate path, cutting
 * plane and extension. The curve is sampled in the same space for mesh and history. */
final class BloodBladesMotion {
    private BloodBladesMotion(){}
    // t, chest yaw/pitch/bank, stance, rear heel, then each hand:
    // offset from shoulder XYZ, azimuth, elevation, cutting plane roll, blade length.
    private static final float[] REST={0,16,5,2,.22f,0,
            -1,7,-4,-31,-28,17,12,   1,6,-5,42,-20,-24,10};
    private static float[] end(int tick){
        float[] f=REST.clone();f[0]=tick;return f;
    }
    private static final float[][][] CLIPS={
        {REST, // Right blade unfurls below the hip, then cuts up past the far shoulder.
         {1.5f,39,13,-9,.71f,0, -4,5,-3,-65,-25,28,13,  0,3,-7,24,19,7,10},
         {2.45f,48,21,-11,1.04f,.2f, -5,5,-2,-74,-19,38,16, -2,1,-7,8,25,20,9},
         {3.28f,11,19,-6,1.13f,.6f, -4,4,-6,-42,-13,43,21,  2,4,-5,52,7,-17,8},
         {4,-26,15,0,1.18f,1.2f, 2,1,-8.4f,-26,20,51,25,  4,6,-1,83,-16,-27,8},
         {5.65f,-56,3,10,.82f,1.55f, 5,-2,-7,42,38,65,21,  3,6,-3,66,-17,-33,9},
         {7,-41,-3,8,.56f,.7f, 3,-1,-7.5f,27,43,47,15,  4,3,-5,65,12,-9,12},
         {9.5f,-7,5,1,.44f,.3f, 0,4,-6,-12,3,20,12,  2,6,-4,54,-14,-21,11},
         end(13)},
        {REST, // Left high-to-low draw. The recovering right hand clears the cutting plane.
         {1.55f,-41,-4,10,.48f,.4f, 2,1,-6,19,23,32,10,  4,-3,-5,63,42,-44,14},
         {2.6f,-52,-6,12,.73f,.2f, -2,4,-5,-47,5,8,9,  3,-5,-5,72,56,-52,19},
         {3.38f,-13,7,6,.92f,.65f, -4,5,-2,-74,-15,12,8,  2,-3,-8,39,30,-54,23},
         {4,26,16,0,1.13f,1.25f, -4,6,-1,-82,-19,29,8,  -2,1,-8.4f,26,21,-51,25},
         {5.72f,57,22,-9,1.19f,.7f, -4,3,-4,-74,2,32,10,  -5,4,-6,-45,-19,-67,19},
         {8,37,17,-6,.9f,.1f, -3,5,-4,-54,-16,24,13,  -3,5,-5,-14,-16,-48,12},
         {11,23,9,1,.48f,0, -1,7,-3,-38,-25,17,12,  1,6,-5,35,-23,-32,11},
         end(14)},
        {REST, // Pivot with short blades. Open one long horizontal edge only on coming round.
         {1.7f,45,21,-9,1.16f,0, -3,5,-5,-60,-13,57,15,  -2,3,-6,-8,-9,-49,12},
         {3.5f,19,12,6,.39f,1.8f, 2,2,-6,12,9,76,9,  -2,5,-6,-4,-14,-68,9},
         {4.7f,4,17,10,.67f,1.25f, -6,2,-5,-63,8,83,16,  4,4,-4,54,4,-76,13},
         {6,-33,14,1,1.04f,.85f, 0,2,-8.9f,42,19,91,27,  6,1,-5,83,10,-86,16},
         {7.2f,-57,12,-8,1.09f,.95f, 6,2,-6,64,-7,102,21,  5,3,-4,82,6,-72,14},
         {8.8f,-64,9,-12,.86f,.65f, 4,3,-6,54,-11,87,16,  1,4,-7,21,4,-50,16},
         {11,-31,14,-6,.71f,0, 1,5,-6,5,-8,48,13,  3,5,-5,44,-13,-35,14},
         {14,6,4,1,.37f,0, -1,6,-5,-20,-20,15,11,  1,6,-5,45,-17,-20,10},
         end(17)},
        {REST, // Spread the blades, hang for a beat, cut on two intersecting diagonals.
         {1.7f,-17,19,-7,1.02f,0, 3,2,-6,29,8,23,11,  -3,5,-6,-19,-23,-34,12},
         {3,2,25,-2,1.27f,0, 4,1,-6,31,18,31,9,  -4,5,-6,-30,-19,-28,9},
         {4.7f,9,8,6,.6f,1.3f, -5,1,-5,-56,22,32,16,  5,3,-4,66,-17,-23,14},
         {6.15f,13,-9,9,.36f,1.8f, -6,-3,-4,-81,43,38,23,  6,3,-4,79,-21,-46,20},
         {6.85f,11,-5,7,.47f,1.5f, -5,-4,-5,-63,38,44,24,  6,3,-5,67,-19,-44,22},
         {8,0,16,0,1.24f,1.15f, 2,-1,-8.4f,13,10,46,28,  -2,3,-8, -13,30,-46,27},
         {9.55f,-8,24,-7,1.32f,.7f, 4,5,-6,53,-16,61,23,  -4,-1,-7,-53,24,-52,23},
         {11.6f,-12,20,-8,1.15f,.3f, 4,5,-6,41,-14,52,16,  -5,0,-6,-45,27,-42,16},
         {14,1,11,-4,.81f,0, -3,5,-6,-42,-19,28,13,  4,4,-6,57,-13,-20,13},
         {17,23,6,3,.47f,0, -2,7,-4,-45,-31,20,11,  2,6,-4,48,-25,-19,10},
         end(22)}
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
        return stage==2?-360*smooth((t-.65f)/7.1f):0;
    }
    static float lift(int stage,float t){
        return switch(stage){
            case 2 -> .25f*pulse(t,1.7f,3.8f,5.85f);
            case 3 -> .76f*pulse(t,3,5.95f,8);
            default -> 0;
        };
    }
    static float[] keys(int stage,float t,float[] entry){
        float[] v=stage<0?REST.clone():sample(CLIPS[stage],t);
        if(entry!=null && stage>=0 && t<1.55f)blend(v,entry,1-smooth(t/1.55f));
        return v;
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
        float az=v[i+3]*DEG,elev=Math.max(-69,Math.min(70,v[i+4]))*DEG;
        var aim=new Matrix3f().rotateY(-az).rotateX(-elev).rotateZ(v[i+5]*DEG);
        var axis=chest.transform(aim.transform(new Vector3f(0,0,-1)));
        var edge=chest.transform(aim.transform(new Vector3f(1,0,0)));
        var normal=new Vector3f(axis).cross(edge);
        // The liquid edge shortens near the floor instead of cutting through the feet.
        float length=v[i+6];
        if(axis.y>.05f)length=Math.min(length,Math.max(3,(23-hand.y)/axis.y));
        return new Blade(hand,axis,edge,normal,length);
    }
}
