package com.lesha_top1972.basedefense.client.weapon;

import net.minecraft.util.math.Vec3d;

/** Short-lived world-space strokes. Axes are supplied by the contact plane, never the camera. */
interface ImpactArt extends InkStroke {
    private static int argb(int rgb,double a){
        return rgb | Math.max(1,Math.min(255,(int)(a*255)))<<24;
    }

    // Travelling crescent with an ink belly, a white-hot ridge and two detached filaments.
    // The leading point runs ahead of the receding tail. No closed circles.
    default void sickle(Ink ink,Vec3d pivot,Vec3d u,Vec3d v,Vec3d depth,
                        double radius,double width,double age,double duration,double phase){
        if(age<0 || age>=duration)return;
        double f=age/duration,front=Math.min(1,.39+f*3.8),tail=f*f;
        double opacity=(1-f*f)*(1-f);
        double[] stops={-.95,-.52,-.16,0,.09,.44,.49,.84,.86};
        int[] color={argb(ink.soot(),0),argb(ink.soot(),opacity),argb(ink.body(),opacity),
                argb(ink.edge(),opacity),argb(ink.hot(),opacity),argb(ink.hot(),0),
                argb(ink.hot(),opacity),argb(ink.edge(),opacity),argb(ink.hot(),opacity)};
        Vec3d[] a=new Vec3d[stops.length],b=new Vec3d[stops.length];
        for(int j=0;j<=24;j++){
            double s=j/24.,x=tail+(front-tail)*s;
            double angle=phase+3.14*x+.49*f;
            Vec3d radial=u.multiply(Math.cos(angle)).add(v.multiply(Math.sin(angle)));
            double taper=Math.sin(Math.PI*s)*(.54+.74*s)*(1-f);
            Vec3d spine=pivot.add(radial.multiply(radius*(.61+.67*x+.19*f)))
                    .add(depth.multiply(radius*(x-.52)*.86));
            for(int k=0;k<b.length;k++){
                double rib=stops[k];
                if(k==0 || k==1)rib+=.13*Math.sin(j*2.42)*Math.sin(j*.84);
                if(k>=5)rib+=.23*Math.sin(s*9+f*2);
                b[k]=spine.add(radial.multiply(width*taper*rib));
            }
            if(j>0)for(int k=0;k<8;k++){
                if(k==6)continue;
                gradient(a[k],b[k],b[k+1],a[k+1],color[k],color[k],color[k+1],color[k+1]);
            }
            Vec3d[] tmp=a;a=b;b=tmp;
        }
    }

    // A thin, broken pressure front. Each continuous piece is stretched along
    // the cut while the softer dust and small splinters lag behind it.
    default void pressure(Ink ink,Vec3d base,Vec3d u,Vec3d v,Vec3d up,
                          double size,double age,double duration,int seed){
        if(age<0 || age>=duration)return;
        double f=age/duration,fade=(1-f)*(1-f),r=size*(.28+2.87*(1-Math.pow(1-f,4)));
        int clear=argb(ink.soot(),0),shadow=argb(ink.soot(),.51*fade);
        int rim=argb(ink.hot(),.93*fade),lip=argb(ink.edge(),.98*fade);
        Vec3d last=null,low=null,top=null;
        for(int j=0;j<=48;j++){
            double angle=j*Math.PI/24;
            double rag=Math.sin(3*angle+seed)*Math.cos(7*angle);
            Vec3d wave=u.multiply(Math.cos(angle)).add(v.multiply(.59*Math.sin(angle)));
            Vec3d p=base.add(wave.multiply(r*(1+.045*rag)));
            Vec3d inner=p.subtract(wave.multiply((.13+.41*f)*size));
            Vec3d tip=p.add(up.multiply(size*(.026+.075*rag*rag)*fade));
            if(j>0 && rag>-.34 && Math.sin(angle*2+seed*.3)>-.72){
                gradient(low,inner,p,last,clear,clear,shadow,shadow);
                gradient(last,p,tip,top,rim,rim,lip,lip);
                if(j%3==1){
                    Vec3d w=up.multiply(size*(.24+rag*rag)*Math.sin(Math.PI*f));
                    gradient(low,inner,inner.add(w),low.add(w.multiply(.52)),shadow,shadow,clear,clear);
                }
            }
            low=inner;last=p;top=tip;
        }
    }

    // Tapered dust eddies. Rise and lateral drift are independent of the frame rate.
    // The dark core falls away first, leaving back-lit, torn trailing edges.
    default void drift(Ink ink,Vec3d base,Vec3d along,Vec3d side,Vec3d up,
                       double half,double age,double duration,int seed){
        double f=age/duration;
        if(f<=0 || f>=1)return;
        double alpha=Math.min(1,f*7)*(1-f)*(1-f);
        int clear=argb(ink.soot(),0),smoke=argb(ink.soot(),.61*alpha);
        int light=argb(ink.hot(),.21*alpha);
        for(int j=0;j<7;j++){
            double a=j*2.4+seed,g=Math.sin(a),slope=.34+.25*Math.cos(4*a);
            Vec3d origin=base.add(along.multiply(half*g*.91)).add(side.multiply(.62*Math.cos(a)));
            Vec3d bottom=null,core=null,top=null;
            for(int k=0;k<=9;k++){
                double t=k/9.,curl=Math.sin(8*t+a-4*f);
                double h=Math.sin(Math.PI*t)*(.18+.63*f)*(.89+.27*curl);
                Vec3d p=origin.add(along.multiply((t-.56)*(.9+1.29*f)+.64*f))
                        .add(up.multiply(.04+f*(slope+.31*curl+.28*t)))
                        .add(side.multiply(.14*curl+.33*g*f));
                Vec3d low=p.subtract(up.multiply(.21*h)),high=p.add(up.multiply(h));
                if(k!=0){
                    gradient(bottom,low,p,core,clear,clear,smoke,smoke);
                    gradient(core,p,high,top,smoke,smoke,clear,clear);
                    if(curl>.16){
                        Vec3d edge=high.subtract(up.multiply(.16*h));
                        gradient(top,high,edge,core,clear,clear,light,clear);
                    }
                }
                bottom=low;core=p;top=high;
            }
        }
    }

    // Forked, tapered streaks that separate into fine incandescent strands.
    default void threads(Ink ink,Vec3d p,Vec3d axis,Vec3d up,Vec3d across,double reach,double f,int seed){
        if(f<0 || f>=1)return;
        for(int j=0;j<11;j++){
            double noise=Math.sin(seed+j*6.97),sign=j%2==0?1:-1;
            double spread=sign*(.04+.52*noise*noise)*(.52+f);
            Vec3d root=p.add(across.multiply(.47*Math.cos(j*2.3))).add(up.multiply(spread));
            Vec3d tip=root.add(axis.multiply(reach*(.67+.31*noise)*(1+.49*f)))
                    .add(up.multiply(-.38*spread));
            Vec3d heel=root.subtract(axis.multiply(reach*(.19+.25*noise*noise)));
            Vec3d w=up.multiply((.009+.021*noise*noise)*(1-f));
            int hot=argb(j%3==1?ink.edge():ink.hot(),1-f);
            gradient(heel,root.add(w),tip,root.subtract(w),argb(ink.hot(),0),hot,argb(ink.hot(),0),hot);
        }
    }
}
