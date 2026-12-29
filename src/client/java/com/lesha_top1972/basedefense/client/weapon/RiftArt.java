package com.lesha_top1972.basedefense.client.weapon;

import net.minecraft.util.math.Vec3d;
import static java.lang.Math.*;

/** The seam is fixed to the swept segment. Only confirmed hits shed glass. */
interface RiftArt extends ImpactArt {
    Ink ABYSS=new Ink(0x050b2b,0x152daa,0x16bcff,0xe0ffff);
    Ink IRIS=new Ink(0x100c36,0x3933ae,0x906bff,0xbfefff);
    Vec3d SKY=new Vec3d(0,1,0);

    private static int pigment(int color,double f){
        return color | (max(1,(int)(255*min(1,f)))<<24);
    }
    private void needle(Vec3d p,Vec3d length,Vec3d width,int color,double opacity){
        if(opacity<.01)return;
        int hot=pigment(color,opacity),cold=pigment(color,0);
        gradient(p.subtract(length),p.add(width),p.add(length),p.subtract(width),cold,hot,hot,cold);
    }
    // Fine converging rays at the mouth. These track the off hand, not the waist.
    default void lockLight(Vec3d mouth,Vec3d axis,float t){
        double charge=RiftMotion.lock(t);
        if(charge<=0)return;
        double flash=KatanaMotion.pulse(t,45,46,49);
        // Orbit out beyond the gauntlets. In model space down is positive Y.
        Vec3d lateralAxis=new Vec3d(1,0,0), along=new Vec3d(0,0,1);
        double wind=KatanaMotion.smooth((t-25)/6)*(1-KatanaMotion.smooth((t-44)/2));
        if(wind>.01){
            for(int j=0;j<3;j++){
                double spin=(t-27)*.28+j*2.09;
                double radius=(1.63-.87*charge)+j*.14;
                var pivot=mouth.add(0,.66,0);
                sickle(j==1?IRIS:ABYSS,pivot,along,SKY,lateralAxis,radius,.13*wind,2,12,spin);
            }
            for(int i=0;i<34;i++){
                double a=i*2.4, r=(i*.617+(46-t)*.051)%1;
                Vec3d ray=new Vec3d(.49*cos(3*a),.88*sin(a)+.49,cos(a));
                Vec3d p=mouth.add(ray.multiply(2.23*r));
                Vec3d w=new Vec3d(0,cos(a),-sin(a)).multiply(.031);
                needle(p,ray.multiply(.19+.16*r),w,0x1945ad,wind);
                needle(p,ray.multiply(.17+.13*r),w.multiply(.51),0x6dffff,wind);
            }
        }
        // Sparks pitch towards the moving mouth and collapse just before the click.
        if(t>32 && t<46){
            double close=KatanaMotion.smooth((t-32)/9);
            double power=close*(1-KatanaMotion.smooth((t-45)/.85f));
            for(int i=0;i<24;i++){
                double phi=i*2.4, u=(i*.618+(46-t)*.18)%1;
                double s=power*sin(PI*u);
                Vec3d p=mouth.add(.59*cos(phi)*u,.63*sin(phi)*u+.52*u*u,(i%2==0?1:-1)*u*(1.41+.78*cos(phi)));
                var blade=along.multiply(.22*s);
                needle(p,blade,SKY.multiply(.041),0x171249,s);
                needle(p,blade,SKY.multiply(.018),0x7afaff,s);
            }
        }
        // Cool rim on the scabbard and a shrinking white line of exposed steel.
        if(t>=33){
            double edge=RiftMotion.gap(t)/16.;
            double glow=KatanaMotion.smooth((t-33)/2)*(1-KatanaMotion.smooth((t-46)/4));
            var lateral=axis.crossProduct(SKY).normalize();
            for(int k:new int[]{-1,1}){
                var lip=mouth.add(lateral.multiply(k*.048));
                if(edge>.003)needle(lip.subtract(axis.multiply(edge*.5)),axis.multiply(edge*.5),
                        SKY.multiply(.027),0xadffff,glow);
                var tip=lip.add(axis.multiply(1.03));
                var w=SKY.multiply(.019);
                gradient(lip,tip,tip.add(w),lip.add(w),pigment(0x48dfff,glow),pigment(0x4864ff,.52*glow),
                        0x01061697,0x011627de);
            }
        }
        for(int i=0;i<12;i++){
            double a=i*2.39996;
            double f=(i*.37+(46-t)*.069+1)%1;
            Vec3d d=new Vec3d(.3*sin(3*a),sin(a),cos(a));
            needle(mouth.add(d.multiply(.50*f)),d.multiply(.085+.12*flash),new Vec3d(0,cos(a),-sin(a)).multiply(.013),
                    i%3==0?0x8866ff:0x47eaff,charge*sin(PI*f));
        }
        needle(mouth,new Vec3d(0,0,.29+1.35*flash),SKY.multiply(.089),0xdcffff,charge);
        needle(mouth,SKY.multiply(.16+.67*flash),new Vec3d(0,0,.018),0x6dddff,charge);
    }
    default void gather(Vec3d pivot,float age){
        double s=RiftMotion.opening(age);
        if(s<=0 || age>=16)return;
        // Two incomplete shells run into the guard, leaving a pinpoint on release.
        var x=new Vec3d(1,0,0);
        var z=new Vec3d(0,0,1);
        for(int j=0;j<2;j++){
            double f=(age-5-j*2)/10;
            if(f<0 || f>=1)continue;
            Vec3d u=j==0?x:z, v=SKY.add((j==0?z:x).multiply(.48)).normalize();
            sickle(j==0?ABYSS:IRIS,pivot,u,v,j==0?z:x,.12+.94*(1-f),.20*s,f*7,10,4*f+j*PI);
        }
        double aperture=sin(PI*s);
        if(aperture>.01){
            var outside=pivot.add(0,-.14,0);
            sickle(ABYSS,outside,z,SKY,x,1.66-.52*s,.20*aperture,2+s*2,11,2.3+2*s);
            sickle(IRIS,outside,z,SKY,x,.98-.29*s,.061*aperture,1+s*2,10,-1.5+s*2);
        }
        for(int j=0;j<17;j++){
            double phi=j*2.4, r=(j*.381+1-age*.052)%1;
            Vec3d d=new Vec3d(cos(phi),.55*sin(3*phi),sin(phi));
            needle(pivot.add(d.multiply(r*r*.94)),d.multiply(.095*r),SKY.multiply(.014),0x70eaff,s*sin(PI*r));
        }
    }
    default void seam(Vec3d start,Vec3d end,double age,CutDirection art){
        Vec3d d=end.subtract(start).normalize(), z=d.crossProduct(SKY).normalize();
        Vec3d mid=start.add(end).multiply(.5).add(0,.97,0);
        double half=start.distanceTo(end)*.5+1.38;
        age*=15./29;
        double a=max(0,1-age/15), blast=1-KatanaMotion.smooth((float)age/7);
        pressure(IRIS,end.add(0,.05,0),d,z,SKY,.78,age,12,32);
        threads(ABYSS,mid,d,SKY,z,half,age/12,9);
        // A wide negative space splits into two receding lips around a hairline.
        stroke(ABYSS,mid,d,SKY,z,half*(.9+.29*(1-a)),.012,.042*a+.31*blast,a,1,17);
        for(int sign:new int[]{-1,1}){
            Vec3d normal=SKY.multiply(sign);
            Vec3d edge=mid.add(normal.multiply(.029+.14*blast)).add(z.multiply(.04*sign));
            stroke(sign>0?ABYSS:IRIS,edge,d,normal,z,half,.045*blast,.012*a+.109*blast,a,1,41+sign);
            for(int k=0;k<7;k++){
                double f=max(0,1-age/(4+.9*k)), w=.006+.021*f;
                double offset=(.10+.036*k)*(.25+blast);
                var p=mid.add(normal.multiply(offset)).add(z.multiply(.13*sin(k*9+sign)))
                        .add(d.multiply(half*(.62*sin(k*2.7+sign)+.12*age)));
                needle(p,d.multiply(half*(.21+.054*k)),SKY.multiply(w),k%2==0?0x47dfff:0xf0ffff,f);
            }
            // A ribbon turns around the line of travel and unravels into violet wire.
            Vec3d prev=null;
            for(int j=0;j<=32;j++){
                double x=j/16.-1, theta=4.8*x+age*.33;
                double r=(.15+.53*sqrt(1-x*x))*(.28+.72*a);
                var p=mid.add(d.multiply(half*x)).add(z.multiply(sign*r*cos(theta))).add(0,sign*r*sin(theta),0);
                if(prev!=null){
                    var w=SKY.multiply(.047*(1-x*x)*a+.003);
                    int col=pigment(sign>0?0x47caff:0x9376ff,art.arc()*a*a);
                    gradient(prev,p,p.add(w),prev.add(w),col,col,0x012639ed,0x012639ed);
                }
                prev=p;
            }
        }
        // Near and far edges, separated in depth so the line crosses the
        // silhouette on either shoulder. The light recedes before the dark slit.
        if(age<10){
            double glow=pow(1-age/10,2);
            for(int sign:new int[]{-1,1}){
                Vec3d rail=mid.add(z.multiply(.42*sign));
                for(int layer=0;layer<3;layer++){
                    double w=(.038+.075*blast)*(1+layer*1.55);
                    Vec3d extent=d.multiply(half*(.91-.08*layer));
                    Vec3d edge=SKY.multiply(w);
                    int hot=pigment(layer==0?0xdbffff:0x009eff,glow*(layer==0?1:.48));
                    for(int k:new int[]{-1,1}){
                        Vec3d a0=rail.subtract(extent),b0=rail.add(extent);
                        gradient(a0,b0,b0.add(edge.multiply(k)),a0.add(edge.multiply(k)),hot,hot,0x01069aff,0x01069aff);
                    }
                }
            }
        }
        if(art.arc()>0)sickle(ABYSS,end.add(0,1,0),d,z,SKY,1.89,.24*art.arc(),age,8,.6);
        drift(IRIS,mid.add(0,-.76,0),d,z,SKY,half,age,14,32);
    }
    // Two jagged banks separate from one luminous horizon. The dark facets
    // give the edge contrast against snow and the back faces read from either side.
    private void horizon(Vec3d center,Vec3d run,Vec3d depth,double age,double size,int seed){
        double open=.42+.58*KatanaMotion.smooth((float)age/4);
        double hold=1-KatanaMotion.smooth((float)(age-6)/16);
        double fade=1-KatanaMotion.smooth((float)(age-12)/17);
        if(fade<=0)return;
        double width=size*(.055+.71*open*hold);
        double span=(4.35+1.43*open)*size;
        for(int sign:new int[]{-1,1}){
            Vec3d normal=SKY.multiply(sign);
            Vec3d[] prev=new Vec3d[7],next=new Vec3d[7];
            int[] colors={pigment(0xe9ffff,fade),pigment(0x27e9ff,fade),pigment(0x1064ef,fade),
                    pigment(0x060923,.97*fade),pigment(0x160b4e,.95*fade),pigment(0x6463ff,.71*fade),0x01162187};
            for(int i=0;i<=48;i++){
                double x=i/24.-1, envelope=pow(max(0,1-x*x),1.6);
                double tooth=.5+.5*sin(seed+sign*i*4.57)*cos(i*.78);
                double h=width*envelope*(.58+.64*tooth);
                Vec3d p=center.add(run.multiply(span*x)).add(depth.multiply(.047*sin(7*x+sign)));
                next[0]=p;
                next[1]=p.add(normal.multiply(.125*h));
                next[2]=p.add(normal.multiply((.15+.16*tooth)*h));
                next[3]=p.add(normal.multiply(.44*h));
                next[4]=p.add(normal.multiply(h));
                next[5]=p.add(normal.multiply(h+.036*envelope));
                next[6]=p.add(normal.multiply(1.7*h+.16*envelope));
                if(i!=0){
                    for(int j=0;j<6;j++)
                        gradient(prev[j],next[j],next[j+1],prev[j+1],colors[j],colors[j],colors[j+1],colors[j+1]);
                    if(tooth>.47){
                        Vec3d toothTip=next[3].add(run.multiply(-sign*.47*envelope));
                        gradient(prev[4],next[4],toothTip,prev[3],colors[4],colors[5],colors[2],colors[3]);
                    }
                }
                Vec3d[] swap=next;next=prev;prev=swap;
            }
        }
        // Small stars trapped between the lips; they move independently of the glass.
        for(int i=0;i<32;i++){
            double x=sin(i*72.24+seed)*.64;
            var p=center.add(run.multiply(span*x)).add(0,width*(1-x*x)*sin(i*9.25)*.63,0);
            var w=SKY.multiply(.014+.013*open);
            needle(p,run.multiply(.09+.12*open),w,0x91edff,fade*hold);
        }
    }

    // Cracks extend out from the line, pause, then peel away as angular panes.
    private void fissures(Vec3d center,Vec3d run,Vec3d side,double age,double size,int seed){
        for(int j=0;j<18;j++){
            double phase=(age-j%4*.62)/28;
            if(phase<=0 || phase>=1)continue;
            double front=min(1,phase*5), release=KatanaMotion.smooth((float)(phase-.35)/.65f);
            double sign=j%2==0?-1:1, x=(j/2-4)*.64;
            double offset=sin(j*3.7+seed);
            Vec3d root=center.add(run.multiply((x+.48*release*offset)*size))
                    .add(side.multiply(.31*cos(j*1.7)+.63*release*offset)).add(0,sign*.23*size,0);
            Vec3d ray=run.multiply(size*(.83*offset+.28*x)).add(0,size*sign*(.76+1.25*abs(cos(j*3.8))),0);
            Vec3d prev=root;
            for(int segment=1;segment<=5;segment++){
                double k=min(front,segment/5.);
                var p=root.add(ray.multiply(k)).add(run.multiply(.19*sin(k*17+j)*size));
                var w=run.multiply((.051-.038*k)*size);
                int ink=pigment(0x110c48,1-release), edge=pigment(j%3==1?0xad97ff:0x64faff,1-release);
                gradient(prev.subtract(w),prev,p,p.subtract(w),ink,edge,edge,ink);
                gradient(prev,prev.add(w),p.add(w),p,edge,ink,ink,edge);
                if(segment==3){
                    var corner=p.add(run.multiply(.34*offset)).add(0,.41*sign*(1+release),0);
                    gradient(prev,p,corner,corner,ink,edge,0x012c35de,0x012c35de);
                }
                prev=p;
                if(k>=front)break;
            }
        }
    }
    default void shatter(Vec3d point,Vec3d d,double age,float height,int seed,CutDirection art){
        Vec3d side=d.crossProduct(SKY).normalize();
        double size=min(1.42,max(.78,height*.55));
        double t=age/38, f=1-t;
        horizon(point,d,side,age,size,seed);
        // Long directional facets flare out from the contact plane. Their ends
        // break apart in depth before the rim drains, leaving the crack behind.
        if(age<13){
            double pulse=1-KatanaMotion.smooth((float)(age-2)/11);
            double travel=1-pow(1-age/13,3);
            for(int j=0;j<26;j++){
                double a=j*2.4+seed, sign=j%2==0?1:-1;
                double slope=sin(a)*(.22+.40*abs(cos(j*3.17)));
                var beam=d.multiply(sign).add(0,slope,0).add(side.multiply(.22*cos(a)));
                var normal=SKY.subtract(d.multiply(sign*slope));
                double length=size*(.81+.72*abs(cos(a)))*(1-.56*travel);
                var center=point.add(beam.multiply((.96+travel*2.16+.41*sin(3*a))*size));
                var head=center.add(beam.multiply(length));
                var tail=center.subtract(beam.multiply(length));
                var w=normal.multiply((.035+.093*abs(sin(j*7.4)))*pulse);
                int blue=pigment(0x1779fe,pulse), hot=pigment(0xc0ffff,pulse);
                gradient(tail,center.add(w),head,center,blue,pigment(0x060d44,pulse),blue,hot);
                gradient(tail,center,head,center.subtract(w.multiply(.33)),blue,hot,blue,hot);
            }
        }
        fissures(point,d,side,age,size,seed);
        pressure(ABYSS,point.add(0,-height*.48,0),d,side,SKY,1.38*size,age-2,21,seed);
        drift(IRIS,point.add(0,-height*.41,0),d,side,SKY,3.5*size,age-3,32,seed);
        for(int sign:new int[]{-1,1}){
            threads(ABYSS,point.add(side.multiply(.56*sign)),d.multiply(sign),SKY,side,4.1*size,age/17,seed+sign);
            if(age>=4)threads(IRIS,point,d.multiply(sign),SKY,side,3.3*size,(age-4)/18,seed+12);
        }
        age*=.56;
        // The wide cut belongs to the snap, not the earlier change of sides.
        double split=1-KatanaMotion.smooth((float)(age-3)/10);
        if(split>0){
            for(int k:new int[]{-1,1}){
                Vec3d plane=point.add(side.multiply(k*.39*size));
                stroke(ABYSS,plane,d,SKY,side,5.15*size,.018,.19*split*split,split,1,seed+k);
                for(int j=0;j<8;j++){
                    double y=(j-3.5)*.088*split;
                    var at=plane.add(d.multiply(sin(j*8.4)*.94)).add(0,y,0);
                    needle(at,d.multiply((3.1+cos(j*4.5))*size),SKY.multiply(.051*split),
                            j%3==0?0x39bfff:0xd1ffff,split);
                }
            }
        }
        // A brief orthogonal glint marks the intersection, followed by tumbling panes.
        if(age<4){
            double k=1-age/4;
            var u=SKY.add(d.multiply(.32)).normalize();
            needle(point,u.multiply(1.68*size),d.multiply(.11*k),0xdaffff,k);
            needle(point,side.multiply(1.6*size),SKY.multiply(.18*k),0x79eaff,k);
        }
        if(art.fracture()==0)return;
        // Paired offset crescents shear apart in the transverse plane. The open
        // sides preserve a gap at eye level, even for a close spectator.
        if(age<9){
            double arc=.29*art.fracture();
            for(int k:new int[]{-1,1}){
                Vec3d across=side.multiply(.82*k).add(0,.53*k,0);
                sickle(k==1?ABYSS:IRIS,point,d,across,SKY,size*2.38,arc,age,9,2.64);
            }
        }
        if(age<7){
            double energy=pow(1-age/7,1.5);
            for(int j=0;j<7;j++){
                double angle=j*2.4+.8;
                Vec3d u=d.multiply(cos(angle)).add(0,.66*sin(angle),0).add(side.multiply(.23*sin(j)));
                Vec3d v=SKY.multiply(cos(angle)).subtract(d.multiply(sin(angle)));
                Vec3d root=point.add(u.multiply(.44+.19*age));
                needle(root,u.multiply(1.37*energy),v.multiply(.058*energy),0x62ffff,energy);
            }
        }
        for(int i=0;i<61;i++){
            double a=seed+i*2.39996, spin=a+age*(.16+.18*sin(i));
            double speed=.38+.62*abs(sin(i*33.7));
            double flight=(1-pow(f,5))*speed*size;
            Vec3d v=d.multiply(3.55*cos(a)+.48).add(side.multiply(1.28*sin(a))).add(0,2.2*sin(a*5.7)+.69,0);
            Vec3d p=point.add(v.multiply(.09+flight)).add(0,-1.21*t*t,0);
            double sz=(i%5==0?.41:.175)*speed*size*sqrt(f)*art.fracture();
            Vec3d longEdge=d.multiply(cos(spin)).add(0,sin(spin),0).multiply(sz);
            Vec3d shortEdge=side.multiply(cos(a-age*.21)).add(d.multiply(-sin(spin))).add(0,cos(spin),0).multiply(sz*.46);
            var tip=p.add(longEdge);
            var heel=p.subtract(longEdge.multiply(.55));
            int hot=pigment(i%3==0?0xb2aaff:0xa6ffff,f);
            int deep=pigment(0x0e1654,.91*f);
            gradient(tip,p.add(shortEdge),heel,p,hot,pigment(0x238aff,f),deep,hot);
            gradient(tip,p,heel,p.subtract(shortEdge),hot,deep,deep,pigment(0x6441c7,f));
            if(age<6)needle(p,v.multiply(.32*f*f),shortEdge.multiply(.34),0x55eaff,1-age/6);
        }
    }
}
