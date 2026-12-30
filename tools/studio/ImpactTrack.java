package com.lesha_top1972.basedefense.client.weapon;

import java.io.*;
import com.lesha_top1972.basedefense.studio.QuadStream;
import java.nio.file.*;
import java.util.ArrayList;
import net.minecraft.util.math.Vec3d;
import static com.lesha_top1972.basedefense.skill.SeveranceSequence.*;

/** One deterministic ideal hit per scheduled contact. */
final class ImpactTrack implements SeveranceFx.Brush, StormArt {
    private final CutDirection art;
    ImpactTrack(CutDirection art){this.art=art;}
    public CutDirection direction(){return art;}
    ImpactTrack(QuadStream stream){this(CutDirection.LIVE);this.stream=stream;}
    private QuadStream stream;
    private double[] localRoot;
    private int frame,firstHit;
    private void emit(int color,Vec3d v){
        if(localRoot==null){
            if(frame<firstHit)throw new IllegalStateException("Impact before contact at frame "+frame);
            stream.vertex(color,v.x,v.y,v.z);
            return;
        }
        double facing=localRoot[2]==0?1:-1;
        stream.vertex(color,localRoot[0]+v.x*facing,1.501-v.y,localRoot[1]-v.z*facing);
    }
    public void gradient(Vec3d a,Vec3d b,Vec3d c,Vec3d d,int ca,int cb,int cc,int cd){
        paint(a,ca);paint(b,cb);paint(c,cc);paint(d,cd);
    }
    private void paint(Vec3d p,int argb){
        emit(argb,p);
    }
    public void quad(Vec3d a,Vec3d b,Vec3d c,Vec3d d,double alpha,int rgb){
        int opacity=(int)(255*Math.min(1,alpha));
        if(opacity<4)return;
        for(var v:new Vec3d[]{a,b,c,d})emit((opacity<<24)|rgb,v);
    }
    void write(Path path,Vec3d foe,Vec3d first,Vec3d second,int sub,boolean rift,java.util.List<java.util.Map<String,Object>> poses)throws IOException{
        var marks=new ArrayList<SeveranceFx.Mark>();
        if(rift){
            marks.add(new SeveranceFx.Mark(-3,Vec3d.ZERO,first,1.8f,RIFT_PASS,28));
            marks.add(new SeveranceFx.Mark(10,new Vec3d(0,0,1),foe.add(0,.9,0),1.8f,RIFT_HIT,41));
        } else {
        marks.add(new SeveranceFx.Mark(-1,Vec3d.ZERO,first,1.8f,TIMELINE.hit(0),30));
        marks.add(new SeveranceFx.Mark(-2,first,second,1.8f,TIMELINE.hit(COUNT),29));
        for(int i=0;i<TIMELINE.count();i++){
            var axis=new Vec3d(0,0,i<COUNT?1:-1);
            marks.add(new SeveranceFx.Mark(i,axis,foe.add(0,.9,0),1.8f,TIMELINE.hit(i),31+i));
        }
        }
        try(var out=new QuadStream(path)){
            stream=out;
            firstHit=(rift?RIFT_PASS:TIMELINE.hit(0))*sub;
            for(int f=0;f<poses.size();f++){
                frame=f;
                for(var m:marks){
                    double t=f/(double)sub-m.birth();
                    if(t>=0 && t<lifeFor(m))draw(m,Vec3d.ZERO,t);
                }
                float age=f/(float)sub;
                if(rift)age=RiftMotion.frame(age);
                boolean lock=rift && RiftMotion.lock(age)>0;
                if(rift?lock || RiftMotion.opening(age)>.02:SeveranceFx.Brush.accent(age)){
                    var frame=poses.get(f);
                    float[] v=(float[])frame.get(lock?"saya":"katana");
                    localRoot=(double[])frame.get("root");
                    var offset=new org.joml.Quaternionf(v[4],v[5],v[6],v[3])
                            .transform(new org.joml.Vector3f(0,2.44f*KatanaMotion.SCALE,0));
                    var guard=new Vec3d((v[0]+offset.x)/16,(v[1]+offset.y)/16,(v[2]+offset.z)/16);
                    if(lock)lockLight(guard,new Vec3d(offset.x,offset.y,offset.z).normalize(),age);else if(rift)gather(guard,age);else drawGuard(guard,age);
                    localRoot=null;
                }
                out.flushFrame();
            }
        }
    }
    private static double lifeFor(SeveranceFx.Mark mark){return SeveranceFx.Brush.life(mark.stage());}
}
