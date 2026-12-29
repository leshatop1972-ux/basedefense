package com.lesha_top1972.basedefense.client.weapon;

import net.minecraft.util.math.Vec3d;
import static java.lang.Math.*;

/** Pressure cones normal to the blow, with a white core and incandescent spall. */
interface RingArt extends ImpactArt {
    Ink VIOLET=new Ink(0x160f3b,0x5425b8,0xd39aff,0xfff7ff);
    Ink ICE=new Ink(0x071343,0x2849c7,0x73ceff,0xf1ffff);
    // Three-quarter view of an expanding bell mouth. The dark band keeps the
    // silhouette on snow, the outside lip separates from it on the last beat.
    private void bell(Vec3d p,Vec3d axis,Vec3d rise,Vec3d side,double f,double scale,int seed){
        if(f<0 || f>=1)return;
        double r=scale*(.21+1.32*(1-pow(1-f,3))),w=scale*.19*(1-f);
        int opacity=(int)(235*(1-f*f))<<24;
        Vec3d prev=null,inner=null,outer=null;
        for(int j=0;j<=56;j++){
            double a=PI*j/28,edge=sin(7*a+seed+f*3);
            Vec3d radial=rise.multiply(cos(a)).add(side.multiply(sin(a)));
            Vec3d q=p.add(radial.multiply(r)).add(axis.multiply(.11*scale*cos(2*a)));
            Vec3d back=q.subtract(axis.multiply(w*(1.22+.42*edge))).subtract(radial.multiply(.06));
            Vec3d lip=q.add(axis.multiply(w*.41)).add(radial.multiply(.032));
            if(j>0 && (edge>-.82 || f<.15)){
                gradient(inner,back,q,prev,opacity|0x211044,opacity|0x331575,opacity|0xad63ff,opacity|0x935cff);
                gradient(prev,q,lip,outer,opacity|0xf5d4ff,opacity|0xf8edff,opacity|0x776bff,opacity|0x8771ff);
            }
            prev=q;inner=back;outer=lip;
        }
    }
    default void clang(Vec3d p,Vec3d forward,int i,double t){
        if(t<0 || t>=18)return;
        var up=new Vec3d(0,1,0);
        var side=forward.crossProduct(up);
        double slope=i==0?-.29:i==1?.43:.07;
        var axis=forward.add(up.multiply(slope)).normalize();
        var rise=side.crossProduct(axis);
        double power=.79+.19*i;
        double fade=max(0,1-t/(i==2?10:7));
        var core=p.subtract(axis.multiply(.89*power));
        // A pinched, double-edged violet line hangs behind the hammer after contact.
        stroke(VIOLET,core,axis,rise,side,1.94*power,.04,.27*power*fade,fade,1,17+i);
        stroke(ICE,core,axis,side,rise,2.14*power,.015,.095*fade,fade,1,7);
        if(i==0)stroke(VIOLET,p,forward.add(up.multiply(.28)),up,side,1.45,0,.11*fade,fade,1,3);
        bell(p.add(axis.multiply(t*.075)),axis,rise,side,t/(9+i*2),power,i);
        if(i==2)bell(p.subtract(axis.multiply(1.03-.065*t)),axis,rise,side,(t-1)/11,1.05,7);
        for(int k=0;k<=i;k++){
            double age=t-1.45*k;
            if(age<0)continue;
            var origin=p.add(axis.multiply(.11*t-.72*k));
            pressure(k==0?VIOLET:ICE,origin,rise,side.multiply(1.6),axis,.58*power,age,10+k*2,7*k+i);
        }
        if(i>0)sickle(VIOLET,p,rise,side,axis,1.03*power,.24,t,8,1.44*i);
        if(i==2){
            stroke(ICE,p.add(axis.multiply(.23)),axis,rise,side,2.64,.05,.14*fade,fade,1,7);
            pressure(ICE,p.add(0,-.76,0),side,forward,up,1.21,t-1,15,5);
            drift(VIOLET,core.add(0,-.61,0),forward,side,up,1.4,t,17,9);
        }
        for(int j=0;j<16+7*i;j++){
            double a=j*2.4+.32*i,life=4+j%8,progress=t/life;
            if(progress>=1)continue;
            var ray=rise.multiply(cos(a)).add(side.multiply(sin(a))).add(axis.multiply(.28+.19*(j%6)));
            var q=p.add(ray.multiply(power*(.13+.21*(j%3)+1.5*progress*(2-progress)))).add(0,-.006*t*t,0);
            var w=axis.multiply(.079*(1-progress));
            var tail=q.subtract(ray.multiply((.32+.08*(j%4))*(1-progress)));
            int alpha=(int)(250*(1-progress))<<24;
            gradient(tail,q.add(w),q.add(ray.multiply(.09)),q.subtract(w),
                    0x01ef3740,alpha|0xff672b,alpha|0xfff7d1,alpha|0xffb646);
        }
    }
}
