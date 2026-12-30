package com.lesha_top1972.basedefense.client.weapon;

import net.minecraft.util.math.Vec3d;
import static java.lang.Math.*;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.pulse;

/** The air follows the fighter. Cuts and their broken wave fronts stay at the hit. */
interface StormArt extends ImpactArt {
    Ink ICE=new Ink(0x071331,0x438fff,0xa6ebff,0xf6ffff);
    Ink HAZE=new Ink(0x091529,0x496397,0x79b6d6,0xbce6ff);
    Vec3d SKY=new Vec3d(0,1,0);

    default void wind(Vec3d feet,Vec3d dir,Vec3d point,float t){
        Vec3d side=SKY.crossProduct(dir);
        double breath=pulse(t,2,15,18)+pulse(t,75,92,95);
        if(breath>.01){
            stroke(ICE,point,dir,SKY,side,.82*breath,0,.074*breath,breath,1,29);
            stroke(ICE,point,SKY,side,dir,.43*breath,0,.048*breath,breath,1,27);
            for(int i=0;i<14;i++){
                double f=1-((t*.115+i*.618)%1),angle=i*2.4+t*.13;
                Vec3d axis=dir.multiply(-1.8).add(side.multiply(cos(angle))).add(SKY.multiply(sin(angle)));
                Vec3d at=point.add(axis.multiply(f*breath));
                quad(at,at.add(SKY.multiply(.022)),at.add(axis.multiply(.18)),at,breath*sin(f*PI),0xa9efff);
            }
        }
        double spin=pulse(t,21,50,75);
        if(spin>.001){
            // Tapered helix. Leave open water between the three turns for the hands.
            for(int j=0;j<3;j++){
                Vec3d prev=null,lip=null;
                for(int k=0;k<=27;k++){
                    double s=k/27.,angle=t*.42+j*2.094-s*4.65;
                    Vec3d radial=side.multiply(cos(angle)).add(dir.multiply(sin(angle)));
                    double r=(.53+(.78+.3*s)*spin)*(1+.087*cos(angle*2));
                    Vec3d p=feet.add(radial.multiply(r)).add(0,.19+.63*j+.72*s+.13*sin(t*.24+j),0);
                    Vec3d q=p.add(0,(.19+.105*j)*sin(s*PI)*spin,0);
                    if(k>0){
                        int a=max(1,(int)(183*spin*sin(s*PI)))<<24;
                        gradient(prev,p,q,lip,0x01051734,0x01051734,a|0x284f97,a|0xd7f6ff);
                        quad(lip,q,q.add(0,.032,0),lip.add(0,.032,0),spin*.83*sin(s*PI),0xb7ecff);
                    }
                    prev=p;lip=q;
                }
            }
        }
        if(t>52 && t<70){
            Vec3d hub=feet.add(0,1,0);
            sickle(ICE,hub,dir,SKY,side,1.79,.67,t-52,17,1.2-(t-52)*.32);
            sickle(HAZE,hub,dir,SKY,side,1.96,.29,t-54,16,4.34-(t-54)*.32);
        }
        pressure(HAZE,feet.add(0,.03,0),dir,side,SKY,.83,t-69,10,26);
    }

    default void wake(Vec3d from,Vec3d to,double age){
        Vec3d dir=to.subtract(from).normalize(),side=SKY.crossProduct(dir);
        double f=1-age/12;
        Vec3d mid=from.lerp(to,.5).add(0,1,0);
        stroke(ICE,mid,dir,SKY,side,from.distanceTo(to)*.5+.73,.17*f,.24*f,f,1,4);
        sickle(ICE,mid,dir,side.add(0,.24,0),SKY,1.79,.4,age,12,-1.86);
        drift(HAZE,mid.add(0,-.8,0),dir,side,SKY,1.39,age,12,5);
    }

    default void impact(Vec3d at,Vec3d dir,int i,double t){
        if(t<0 || t>=22)return;
        Vec3d side=SKY.crossProduct(dir);
        double f=max(0,1-t/(i==2?16:10));
        if(i==0){
            stroke(ICE,at,dir.add(0,.14,0),SKY,side,2.51,.12,.24*f,f,1,3);
            sickle(ICE,at,dir,side.add(0,.32,0),SKY,1.53,.34,t,11,-.93);
        }else if(i==1){
            sickle(ICE,at,dir,SKY.negate(),side,1.87,.54,t,14,-1.64);
            sickle(HAZE,at,side,dir,SKY,1.65,.37,t-3,13,1.1);
            stroke(ICE,at,dir.add(0,-.57,0),SKY,side,2.28,-.28,.23*f,f,1,18);
            pressure(ICE,at.add(0,-.84,0),dir,side,SKY,1.14,t-2,13,15);
        }else{
            // Three diagonal notches peel off the straight, sustained spear line.
            stroke(ICE,at,dir,SKY,side,3.54+.41*(1-f),0,.44*f*f,f,1,77);
            stroke(ICE,at,dir,side,SKY,3.05,0,.27*f,f,1,64);
            for(int k=-1;k<=1;k++){
                double d=t-(k+1)*.81;
                if(d<0 || d>11)continue;
                Vec3d p=at.add(dir.multiply(k*.71+d*.069));
                Vec3d diagonal=dir.multiply(.56).add(0,-.86,0);
                stroke(ICE,p,diagonal,dir,side,1.38+.31*cos(k),0,.19*(1-d/11),1-d/11,min(1,.63+d*.47),k+4);
            }
            sickle(ICE,at,side,SKY,dir,1.27,.33,t-1,14,-1.7);
            sickle(ICE,at,side,SKY,dir,1.5,.23,t-2,15,1.46);
            pressure(ICE,at.add(0,-.78,0),dir,side,SKY,1.29,t,16,11);
            if(t<10)threads(ICE,at,dir,SKY,side,2.31,t/10,14);
        }
        drift(HAZE,at,dir,side,SKY,1.22+i*.32,t,22,31+i);
        for(int j=0;j<12+i*6;j++){
            double a=j*2.4,life=7+j%11,age=t/life;
            if(age>=1)continue;
            Vec3d axis=dir.multiply(.46+.92*sin(j*13.)).add(side.multiply(cos(a))).add(0,sin(a),0);
            Vec3d tip=at.add(axis.multiply((.23+age*(2-age))*(1+i*.28))).add(0,-.81*age*age,0);
            Vec3d w=side.add(SKY).multiply(.048*(1-age));
            quad(tip,tip.add(w),tip.subtract(axis.multiply(.42*(1-age))),tip.subtract(w),1-age,j%3==0?0x5782ff:0xdaffff);
        }
    }
    void quad(Vec3d a,Vec3d b,Vec3d c,Vec3d d,double alpha,int rgb);
}
