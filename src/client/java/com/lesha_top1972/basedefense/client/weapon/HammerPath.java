package com.lesha_top1972.basedefense.client.weapon;

import org.joml.Vector3f;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.DEG;

/** The last part of a second of actual motion, not an assumed dash path.
 * Sampling on the tick boundary makes a turn trace the same arc at different FPS. */
final class HammerPath {
    record Root(double x,double y,double z,float yaw,float pitch){
        Root mix(Root other,float weight){
            var angle=Math.IEEEremainder(other.yaw-yaw,360);
            return new Root(x+(other.x-x)*weight,y+(other.y-y)*weight,z+(other.z-z)*weight,
                    yaw+(float)angle*weight,pitch+(other.pitch-pitch)*weight);
        }
        Vector3f inFrame(Root now,float pivot){
            float dx=(float)(x-now.x)*16, dz=(float)(z-now.z)*16;
            float cos=(float)Math.cos(now.yaw*DEG),sin=(float)Math.sin(now.yaw*DEG);
            return new Vector3f(dx*cos+dz*sin,(float)(now.y-y)*16,dx*sin-dz*cos).rotateY(-pivot*DEG);
        }
    }
    private final Root[] ticks=new Root[7];
    private int size;
    void push(Root next){
        if(size>0){
            double x=next.x-ticks[0].x,y=next.y-ticks[0].y,z=next.z-ticks[0].z;
            if(x*x+y*y+z*z>2.25)size=0;
        }
        size=Math.min(size+1,ticks.length);
        System.arraycopy(ticks,0,ticks,1,size-1);
        ticks[0]=next;
    }
    float available(float partial){return Math.max(0,size-1-partial);}
    Root sample(float ago){
        if(size==0)return new Root(0,0,0,0,0);
        float back=Math.max(0,Math.min(size-1,ago));
        int i=(int)back;
        return i==size-1?ticks[i]:ticks[i].mix(ticks[i+1],back-i);
    }
}
