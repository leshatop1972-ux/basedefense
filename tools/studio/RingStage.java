package com.lesha_top1972.basedefense.client.weapon;

import com.google.gson.Gson;
import com.lesha_top1972.basedefense.client.skill.*;
import com.lesha_top1972.basedefense.studio.QuadStream;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import java.nio.file.*;
import java.util.*;
import static com.lesha_top1972.basedefense.skill.SkillTimeline.RING;
import static com.lesha_top1972.basedefense.client.weapon.Export.poseAt;

/** Flat, clear run to a standing opponent. Pressure bursts assume all contacts land. */
final class RingStage {
    private static Vec3d position(double gap,float t){
        double z=0;
        for(int left=6;left>0;left--){
            double max=.83*(left==6?.35:left==5?.7:left==1?.55:1);
            z+=Math.max(0,Math.min(gap-1.96-z,max))*Math.max(0,Math.min(1,t-RING.hit(0)+1+left));
        }
        return new Vec3d(0,0,z);
    }
    private static void chargeVertex(List<Float> glow,HammerMotion.Frame frame,Vec3d pos,Vec3d v,int color){
        var p=frame.inPlayer(new org.joml.Vector3f((float)v.x,(float)v.y,(float)v.z)).div(16);
        float k=(color>>>24)/65025f;
        Collections.addAll(glow,p.x,(float)pos.z-p.z,1.5f-p.y,
                ((color>>16)&255)*k,((color>>8)&255)*k,(color&255)*k);
    }
    static void export(Path out,double gap,boolean armor,int side,int sub)throws Exception{
        var mesh=new ArrayList<double[]>();
        for(var f:HammerMesh.studioFaces())for(var p:List.of(f.a(),f.b(),f.c(),f.d()))
            mesh.add(new double[]{p.x,p.y,p.z,f.rgb()});
        Files.writeString(out.resolveSibling("fittings.json"),new Gson().toJson(Map.of("hammer",mesh)));
        var input=new HammerMotion.Input(RingMotion.TRACK,null,0,0,0,0,0,0,armor?.6f:0,true,false,12,0,-1,1);
        var frames=new ArrayList<Map<String,Object>>();
        var foe=new Vec3d(0,0,gap);
        try(var stream=new QuadStream(out.resolveSibling("impact.bin"))){
            RingArt brush=(a,b,c,d,ca,cb,cc,cd)->{
                stream.vertex(ca,a.x,a.y,a.z);stream.vertex(cb,b.x,b.y,b.z);
                stream.vertex(cc,c.x,c.y,c.z);stream.vertex(cd,d.x,d.y,d.z);
            };
            for(int j=0;j<=RING.duration()*sub;j++){
                float t=j/(float)sub;
                var frame=input.frame(t);
                var r=frame.body();
                var pos=position(gap,t);
                var row=new LinkedHashMap<String,Object>();
                row.put("root",new double[]{0,pos.z,frame.pivot()});
                row.put("lift",frame.lift());
                var shot=SpearView.compose(pos.add(0,1.62,0),new Vec3d(0,0,1),
                        SpearView.offset(0,0,side*SpearView.ringWidth(t,side),0,1),0);
                var eye=shot.position();
                row.put("camera",new double[]{eye.x,eye.z,eye.y,shot.yaw(),shot.pitch(),0});
                row.put("shade",CombatShade.ring(t).channels());
                row.put("body",poseAt(r.neck(),r.chest().getNormalizedRotation(new Quaternionf())));
                row.put("head",poseAt(r.neck(),new Quaternionf().rotateY(frame.headYaw()).rotateX(frame.headPitch(0))));
                row.put("hammer",poseAt(r.butt(),r.rotation()));
                float roll=frame.keys()[HammerTracks.ROLL]*.0017f,elbow=frame.keys()[HammerTracks.ELBOW];
                row.put("right",StageAccess.arm(r.chest(),r.right(),r.lead(),-1,roll,elbow));
                row.put("left",StageAccess.arm(r.chest(),r.left(),r.rear(),1,-roll*.6f,.09f+elbow*.67f));
                row.put("legs",new float[]{frame.hip(),frame.legs().angle(),frame.legs().roll(),frame.plant()});
                row.put("heel",frame.keys()[HammerTracks.HEEL]);
                List<Float> glow=new ArrayList<>();
                RingArt windup=(a,b,c,d,ca,cb,cc,cd)->{
                    chargeVertex(glow,frame,pos,a,ca);chargeVertex(glow,frame,pos,b,cb);
                    chargeVertex(glow,frame,pos,c,cc);chargeVertex(glow,frame,pos,d,cd);
                };
                windup.charge(r,t);
                if(!glow.isEmpty())row.put("star",glow);
                frames.add(row);
                for(int i=0;i<3;i++)brush.clang(foe.add(0,i==0?.97:i==1?1.47:1.15,-.3),new Vec3d(0,0,1),i,t-RING.hit(i));
                stream.flushFrame();
            }
        }
        Files.writeString(out,new Gson().toJson(new Export.Take("metal_ring",sub*20,gap,armor,1,
                List.of(sub*RING.hit(0),sub*RING.hit(1),sub*RING.hit(2)),frames)));
    }
}
