package com.lesha_top1972.basedefense.client.weapon;

import java.io.*;
import java.nio.file.*;
import java.util.ArrayList;
import net.minecraft.util.math.Vec3d;
import static com.lesha_top1972.basedefense.skill.SeveranceSequence.*;

/** One deterministic ideal hit per scheduled contact. Big-endian ARGB + 4 xyz vertices. */
final class ImpactTrack implements SeveranceFx.Brush {
    private final ByteArrayOutputStream buffer=new ByteArrayOutputStream();
    private final DataOutputStream data=new DataOutputStream(buffer);
    public void quad(Vec3d a,Vec3d b,Vec3d c,Vec3d d,double alpha,int rgb){
        int opacity=(int)(255*Math.min(1,alpha));
        if(opacity<4)return;
        try{
            data.writeInt((opacity<<24)|rgb);
            for(var v:new Vec3d[]{a,b,c,d}){
                data.writeFloat((float)v.x);
                data.writeFloat((float)v.z);
                data.writeFloat((float)v.y);
            }
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    void write(Path path,Vec3d foe,Vec3d first,Vec3d second,int sub)throws IOException{
        var marks=new ArrayList<SeveranceFx.Mark>();
        marks.add(new SeveranceFx.Mark(-1,Vec3d.ZERO,first,1.8f,TIMELINE.hit(0),30));
        marks.add(new SeveranceFx.Mark(-2,first,second,1.8f,TIMELINE.hit(COUNT),29));
        for(int i=0;i<TIMELINE.count();i++){
            var axis=new Vec3d(0,0,i<COUNT?1:-1);
            marks.add(new SeveranceFx.Mark(i,axis,foe.add(0,.9,0),1.8f,TIMELINE.hit(i),31+i));
        }
        try(var out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(path)))){
            for(int f=0;f<=LENGTH*sub;f++){
                buffer.reset();
                for(var m:marks){
                    double t=f/(double)sub-m.birth();
                    if(t>=0 && t<lifeFor(m))draw(m,Vec3d.ZERO,t);
                }
                out.writeInt(buffer.size()/52);
                buffer.writeTo(out);
            }
        }
    }
    private static double lifeFor(SeveranceFx.Mark mark){return SeveranceFx.Brush.life(mark.stage());}
}
