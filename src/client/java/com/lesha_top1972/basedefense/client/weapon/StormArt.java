package com.lesha_top1972.basedefense.client.weapon;

import net.minecraft.util.math.Vec3d;
import static java.lang.Math.*;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.pulse;

/** The air follows the fighter. Cuts and their broken wave fronts stay at the hit. */
interface StormArt extends ImpactArt {
    Ink ICE=new Ink(0x071331,0x438fff,0xa6ebff,0xf6ffff);
    Ink HAZE=new Ink(0x091529,0x496397,0x79b6d6,0xbce6ff);
    Vec3d SKY=new Vec3d(0,1,0);

    // Two overlapping tapered arcs. The inner white lip runs ahead of the
    // broken blue edge, then the plane tips over as the point comes down.
    private void wheel(Vec3d center,Vec3d along,Vec3d vertical,double phase,double radius,double power){
        if(power<.015)return;
        Vec3d a=null,b=null,c=null,d=null;
        for(int k=0;k<=42;k++){
            double s=k/42.,theta=phase-s*5.48;
            Vec3d ray=along.multiply(cos(theta)).add(vertical.multiply(sin(theta)));
            double w=power*pow(sin(PI*s),.76)*(.55+.51*s);
            Vec3d edge=center.add(ray.multiply(radius*(.93+.1*s)));
            Vec3d inner=edge.subtract(ray.multiply(w*(.39+.09*sin(s*49))));
            Vec3d hot=edge.subtract(ray.multiply(.165*w));
            Vec3d rim=edge.add(ray.multiply(.08*w));
            if(k>0){
                int opacity=max(1,(int)(249*power))<<24;
                gradient(a,inner,hot,b,((int)(70*power+1)<<24)|0x001b57,((int)(70*power+1)<<24)|0x001b57,opacity|0x306aff,opacity|0x306aff);
                quad(b,hot,edge,c,power,0xe9ffff);
                gradient(c,edge,rim,d,opacity|0x9adfff,opacity|0x9adfff,0x012755ff,0x012755ff);
                if(s>.21 && s<.89)quad(d,rim,rim.add(ray.multiply(.021)),d.add(ray.multiply(.021)),power*.89,0xbdeaff);
            }
            a=inner;b=hot;c=edge;d=rim;
        }
    }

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
        // Air pulled backwards by each acceleration, including a missed thrust.
        double rush=pulse(t,14,18,23)+pulse(t,56,60,64)+pulse(t,90,94,101);
        if(rush>.015){
            for(int k=0;k<19;k++){
                double angle=k*2.4,progress=(t*.29+.618*k)%1;
                Vec3d radial=side.multiply(cos(angle)).add(SKY.multiply(sin(angle)));
                Vec3d head=feet.add(0,1,0).add(radial.multiply(.57+.39*progress))
                        .add(dir.multiply(.9-3.6*progress));
                Vec3d tail=head.subtract(dir.multiply((.44+1.52*rush)*(.6+.39*cos(k))));
                Vec3d width=radial.multiply(.045*rush*sin(PI*progress));
                quad(head,head.add(width),tail,tail.add(width.multiply(-.13)),rush*(1-progress),k%3==0?0xffffff:0x739aff);
            }
        }
        double spin=pulse(t,18,46,75);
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
        if(t>51 && t<78){
            Vec3d hub=feet.add(0,1,0);
            double flip=KatanaMotion.smooth((t-61)/7);
            Vec3d plane=SKY.multiply(cos(flip*1.32)).add(side.multiply(sin(flip*1.32)));
            double phase=1.28-(t-51)*.54;
            double power=pulse(t,51,58,67)+.87*pulse(t,64,68,78);
            wheel(hub,dir,plane,phase,1.69+.45*flip,power);
            wheel(hub,dir,plane,phase+PI,1.87+.51*flip,.63*power);
            sickle(ICE,hub,dir,side.add(0,.18,0),SKY,2.22,.48,t-67,10,-1.7);
        }
        pressure(HAZE,feet.add(0,.03,0),dir,side,SKY,.83,t-69,10,26);
    }

    default void wake(Vec3d from,Vec3d to,double age){
        Vec3d dir=to.subtract(from).normalize(),side=SKY.crossProduct(dir);
        double f=1-age/12;
        Vec3d mid=from.lerp(to,.5).add(0,1,0);
        stroke(ICE,mid,dir,SKY,side,from.distanceTo(to)*.5+.73,.17*f,.24*f,f,1,4);
        sickle(ICE,mid,dir,side.add(0,.24,0),SKY,2.17,.65,age,12,-1.86);
        drift(HAZE,mid.add(0,-.8,0),dir,side,SKY,1.39,age,12,5);
    }

    default void impact(Vec3d at,Vec3d dir,int i,double t){
        if(t<0 || t>=22)return;
        Vec3d side=SKY.crossProduct(dir);
        double f=max(0,1-t/(i==2?16:10));
        if(i==0){
            stroke(ICE,at,dir.add(0,.14,0),SKY,side,2.96,.12,.39*f,f,1,3);
            sickle(ICE,at,dir,side.add(0,.32,0),SKY,1.53,.34,t,11,-.93);
        }else if(i==1){
            sickle(ICE,at,dir,SKY.negate(),side,1.87,.54,t,14,-1.64);
            sickle(HAZE,at,side,dir,SKY,1.65,.37,t-3,13,1.1);
            stroke(ICE,at,dir.add(0,-.57,0),SKY,side,2.28,-.28,.23*f,f,1,18);
            pressure(ICE,at.add(0,-.84,0),dir,side,SKY,1.14,t-2,13,15);
        }else{
            // Three diagonal notches peel off the straight, sustained spear line.
            stroke(ICE,at,dir,SKY,side,4.54+.41*(1-f),0,.51*f*f,f,1,77);
            stroke(ICE,at,dir,side,SKY,3.05,0,.27*f,f,1,64);
            for(int k=-1;k<=1;k++){
                double d=t-(k+1)*.81;
                if(d<0 || d>11)continue;
                Vec3d p=at.add(dir.multiply(k*.71+d*.069));
                Vec3d diagonal=dir.multiply(.56).add(0,-.86,0);
                stroke(ICE,p,diagonal,dir,side,1.65+.31*cos(k),0,.29*(1-d/11),1-d/11,min(1,.63+d*.47),k+4);
            }
            // A shock cone runs past the target while the central line hangs in the air.
            if(t<12){
                double q=t/12;
                Vec3d front=at.add(dir.multiply(.25+2.7*q));
                for(int k=0;k<26;k++){
                    double a=k*2*PI/26;
                    Vec3d ray=side.multiply(cos(a)).add(SKY.multiply(sin(a)));
                    Vec3d lip=front.add(ray.multiply(.41+.78*q));
                    Vec3d tail=lip.add(ray.multiply(.38+.26*sin(13*a+.6))).subtract(dir.multiply(.83+.23*sin(k)));
                    quad(front,lip,tail,front,.28*(1-q),0x72aaff);
                    quad(lip,lip.add(dir.multiply(.12)),tail,lip,.93*(1-q),0xf0ffff);
                }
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
