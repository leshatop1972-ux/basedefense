package com.lesha_top1972.basedefense.weather;

/** Sparse world-space elliptical basins. One candidate per 12x12 cell, no per-block random spots. */
public final class PuddleField {
    public static final int CELL=12;
    public record Patch(double x,double z,double rx,double rz,double angle,float threshold,long seed,double cos,double sin) {
        public Patch(double x,double z,double rx,double rz,double angle,float threshold,long seed) {
            this(x,z,rx,rz,angle,threshold,seed,Math.cos(angle),Math.sin(angle));
        }
        public double u(double wx,double wz) {
            double dx=wx-x,dz=wz-z; return (dx*cos+dz*sin)/rx;
        }
        public double v(double wx,double wz) {
            double dx=wx-x,dz=wz-z; return (-dx*sin+dz*cos)/rz;
        }
        /** Conservative maximum footprint, including irregularities and the renderer's edge margin. */
        public boolean mayTouch(int bx,int bz) {
            double radius=1.295*Math.max(rx,rz)+.708;
            double dx=bx+.5-x,dz=bz+.5-z;
            return dx*dx+dz*dz<=radius*radius;
        }
        public float fill(float wet) { return WeatherModel.clamp((wet-threshold)*2.5f); }
        public static double edge(double u,double v,float fill) {
            double angle=Math.atan2(v,u);
            return (.67+.33*fill)*(1+.11*Math.sin(angle*5+1.1)+.065*Math.sin(angle*9-1.8))-Math.hypot(u,v);
        }
    }
    private static long hash(long x,long z) {
        long n=x*0x632BE59BD9B4E019L^z*0x9E3779B97F4A7C15L;
        n=(n^(n>>>30))*0xBF58476D1CE4E5B9L;
        n=(n^(n>>>27))*0x94D049BB133111EBL; return n^(n>>>31);
    }
    private static double unit(long h,int shift) {return ((h>>>shift)&65535)/65535.0;}
    public static Patch at(int x,int z) {
        int cx=Math.floorDiv(x,CELL),cz=Math.floorDiv(z,CELL);
        long s=hash(cx,cz);
        if(unit(s,0)>.64) return null;
        return new Patch(cx*CELL+3.9+unit(s,11)*4.2,cz*CELL+3.9+unit(s,27)*4.2,
                1.65+unit(s,17)*1.4,1.03+unit(s,43)*1.15,unit(s,34)*Math.PI*2,
                .47f+(float)unit(s,7)*.25f,s);
    }
    private PuddleField() {}
}
