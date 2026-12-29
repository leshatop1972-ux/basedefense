package com.lesha_top1972.basedefense.client.weapon;

import net.minecraft.util.math.Vec3d;

/** World-space brush shared by live combat and the studio. The fibres are
 * registered to the stroke, not the frame, so they never crawl in slow motion. */
interface InkStroke {
    void gradient(Vec3d a,Vec3d b,Vec3d c,Vec3d d,int ca,int cb,int cc,int cd);

    record Ink(int soot,int body,int hot,int edge) {}
    private static int tint(int rgb,double alpha){
        return (Math.max(1,Math.min(255,(int)(255*alpha)))<<24)|rgb;
    }

    // A single strip across the width, including the falloff on both sides.
    // The broken back edge and the smooth cutting edge have different tangents.
    default void stroke(Ink ink,Vec3d origin,Vec3d along,Vec3d across,Vec3d depth,
                        double span,double bow,double size,double alpha,double reveal,int seed){
        if(size<.008 || alpha<.025 || reveal<=0)return;
        int steps=size>.16?22:11;
        int[] color={tint(ink.soot,0),tint(ink.soot,.91*alpha),tint(ink.soot,alpha),
                tint(ink.body,alpha),tint(ink.hot,alpha),tint(ink.edge,alpha),
                tint(ink.edge,alpha),tint(ink.hot,.53*alpha),tint(ink.hot,0)};
        Vec3d[] prev=new Vec3d[9],row=new Vec3d[9];
        for(int k=0;k<=steps;k++){
            double s=k/(double)steps,x=2*s*reveal-1;
            double arch=1-x*x;
            double grain=Math.sin(2.78*k+seed)*Math.sin(.97*k-seed);
            double taper=Math.pow(4*s*(1-s),.74)*(1.08-.57*x);
            Vec3d pos=origin.add(along.multiply(span*x)).add(across.multiply(bow*arch))
                    .add(depth.multiply(arch*(.34*x*bow+.21*size)));
            Vec3d w=across.multiply(size*taper);
            double ragged=.91+.32*grain+.09*Math.sin(.72*k+seed);
            row[0]=pos.subtract(w.multiply(ragged+.31));
            row[1]=pos.subtract(w.multiply(ragged));
            row[2]=pos.subtract(w.multiply(.44+.17*grain));
            row[3]=pos.subtract(w.multiply(.14+.14*grain));
            row[4]=pos.add(w.multiply(.075));
            row[5]=pos.add(w.multiply(.18));
            row[6]=pos.add(w.multiply(.267+.026*grain));
            row[7]=pos.add(w.multiply(.39));
            row[8]=pos.add(w.multiply(1.14));
            if(k>0){
                for(int j=0;j<8;j++)gradient(prev[j],row[j],row[j+1],prev[j+1],
                        color[j],color[j],color[j+1],color[j+1]);
                if(size>.12 && grain>-.33 && k>1){
                    Vec3d a=prev[1].subtract(w.multiply(.11)),b=row[1].subtract(w.multiply(.18));
                    Vec3d tail=a.subtract(along.multiply(span*(.09+.09*grain))).subtract(w.multiply(.19));
                    gradient(tail,b,b.add(w.multiply(.045)),a.add(w.multiply(.08)),color[0],color[2],color[3],color[1]);
                }
            }
            Vec3d[] swap=prev;prev=row;row=swap;
        }
    }
}
