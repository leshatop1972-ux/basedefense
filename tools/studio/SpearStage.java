package com.lesha_top1972.basedefense.client.weapon;

import com.google.gson.Gson;
import com.lesha_top1972.basedefense.client.skill.StageAccess;
import com.lesha_top1972.basedefense.studio.QuadStream;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import java.nio.file.*;
import java.util.*;
import static com.lesha_top1972.basedefense.weapon.SpearSequence.*;
import static com.lesha_top1972.basedefense.client.weapon.Export.poseAt;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;

/** Two buffered chains in place with the shoulder camera and ideal, stationary contacts. */
final class SpearStage {
    static void export(Path out,double gap,boolean armor,int side,int sub)throws Exception{
        var mesh=new Fittings();
        new SpearRender.Mesh(mesh,new org.joml.Matrix4f(),new org.joml.Matrix3f(),0,0).build();
        Files.writeString(out.resolveSibling("fittings.json"),new Gson().toJson(Map.of("spear",mesh.rows)));
        var frames=new ArrayList<Map<String,Object>>();
        var hits=new ArrayList<Integer>();
        var ids=new ArrayList<Integer>();
        var eye=new Vec3d(0,1.62,0);
        var axis=new Vec3d(0,0,1);
        float entryWidth=0;
        double reach=gap-.3;
        if(reach<=0 || reach>REACH)throw new IllegalArgumentException("stationary spear range");
        float[] entry=null;
        try(var stream=new QuadStream(out.resolveSibling("impact.bin"))){
            ImpactArt brush=(a,b,c,d,ca,cb,cc,cd)->{
                stream.vertex(ca,a.x,a.y,a.z);stream.vertex(cb,b.x,b.y,b.z);
                stream.vertex(cc,c.x,c.y,c.z);stream.vertex(cd,d.x,d.y,d.z);
            };
            for(int n=0;n<2*COUNT;n++){
                int id=clip(n%COUNT,n>=COUNT);
                var b=beat(id);
                hits.add(frames.size()+b.hit()*sub);
                ids.add(id);
                int length=n==2*COUNT-1?b.length()*sub+1:b.next()*sub;
                for(int j=0;j<length;j++){
                    float t=SpearMotion.clock(id,j/(float)sub);
                    float weight=entry!=null && t<2?1:SpearMotion.weight(id,t);
                    var v=SpearMotion.pose(id,t,entry,0,0,0,0,weight);
                    var legs=step(v[12],weight,0,1,false);
                    float hip=12+legs.drop();
                    var r=SpearMotion.perform(v,hip,0,armor?.55f:0,id,t);
                    var row=new LinkedHashMap<String,Object>();
                    row.put("root",new double[]{0,0,SpearMotion.turn(id,t)});
                    row.put("lift",SpearMotion.lift(id,t));
                    float width=SpearMotion.framing(id,t)+entryWidth*(1-smooth(t/4));
                    var view=SpearView.compose(eye,axis,SpearView.offset(0,0,side*(1+width),0),0);
                    var camera=view.position();
                    row.put("camera",new double[]{camera.x,camera.z,camera.y,view.yaw(),view.pitch(),0});
                    row.put("shade",new int[]{3,0,0,0,0,0});
                    row.put("body",poseAt(r.neck(),r.chest().getNormalizedRotation(new Quaternionf())));
                    row.put("head",poseAt(r.neck(),new Quaternionf().rotateY(Math.max(v[1]-83,Math.min(0,v[1]+83))*DEG*weight)));
                    row.put("spear",poseAt(r.butt(),r.rotation()));
                    float elbow=Math.max(-.2f,Math.min(.45f,v[8]/80))*weight;
                    row.put("right",StageAccess.arm(r.chest(),r.right(),r.rear(),-1,v[11]*.0017f,elbow));
                    row.put("left",StageAccess.arm(r.chest(),r.left(),r.lead(),1,-v[11]*.00102f,.46f*SpearMotion.release(id,t)-.25f*elbow));
                    row.put("legs",new float[]{hip,legs.angle(),legs.roll(),weight});
                    row.put("heel",v[13]*weight);
                    for(int k=n;k>=0;k--){
                        float age=(frames.size()-hits.get(k))/(float)sub;
                        if(age>=13)break;
                        if(age>=0)SpearImpact.paint(brush,eye.add(0,0,reach),axis,ids.get(k),tipRange(reach),true,age);
                    }
                    stream.flushFrame();
                    frames.add(row);
                }
                entryWidth=SpearMotion.framing(id,b.next());
                entry=SpearMotion.pose(id,b.next(),entry,0,0,0,0);
            }
        }
        Files.writeString(out,new Gson().toJson(new Export.Take("spear",sub*20,gap,armor,1,hits,frames)));
    }
}
