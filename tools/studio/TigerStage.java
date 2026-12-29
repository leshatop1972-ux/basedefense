package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.studio.QuadStream;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import static com.lesha_top1972.basedefense.skill.TestSequence.*;

/** Reuse the rehearsal's pursuit, but world-lock each impact on its own contact tick. */
public record TigerStage(Score score,double gap,int side,boolean moving) {
    private record Shot(Vec3d actor,Vec3d foe,float turn) {}
    private Shot at(float t){
        var p=Rehearsal.route(score,t,moving,gap);
        var q=Rehearsal.foe(t,moving);
        return new Shot(new Vec3d(p.x,0,p.z+gap),new Vec3d(q.x,0,q.z+gap),
                (float)Math.atan2(q.x-p.x,q.z-p.z));
    }
    private static int channel(float c){return Math.max(0,Math.min(255,Math.round(255*c)));}
    private static void vertex(QuadStream out,Vec3d base,float turn,Vector3f p,float[] col){
        var v=new Vector3f(p).rotateY(turn);
        int argb=channel(col[3])<<24|channel(col[0])<<16|channel(col[1])<<8|channel(col[2]);
        out.vertex(argb,v.x+base.x,v.y,v.z+base.z);
    }
    private static TigerSweep.Canvas canvas(QuadStream out,Vec3d origin,float turn){
        return (a,b,c,d,e,f,g,h)->{
            vertex(out,origin,turn,a,e);vertex(out,origin,turn,b,f);
            vertex(out,origin,turn,c,g);vertex(out,origin,turn,d,h);
        };
    }
    public void frame(float t,java.util.Map<String,Object> data,QuadStream out){
        var now=at(t);
        var past=at(Math.max(0,t-3));
        var lag=TigerCamera.lag(now.actor,now.foe,past.actor.add(past.foe).multiply(.5));
        var camera=TigerCamera.compose(score,t,0,side,0,now.actor,now.foe,lag,1.8,.6,
                Math.tan(Math.toRadians(35)),16./9,1);
        float yaw=(float)-Math.toDegrees(now.turn);
        var view=TigerCamera.transition(camera,t,now.actor.add(0,1.62,0),yaw,0,1.15f);
        var p=view.pivot();
        data.put("camera",new double[]{p.x,p.z,p.y,view.yaw(),view.pitch(),view.distance()});
        data.put("root",new double[]{now.actor.x,now.actor.z,yaw});
        data.put("foe",new double[]{now.foe.x,now.foe.z,yaw+180});
        TigerSweep.swing(t,score,canvas(out,now.actor,now.turn));
        for(int i=0;i<COUNT;i++){
            float age=t-hit(i);
            if(age<0 || age>=15)continue;
            var hit=at(hit(i));
            var base=hit.foe.subtract(hit.foe.subtract(hit.actor).normalize().multiply(1.72));
            TigerSweep.contact(canvas(out,base,hit.turn),i,age);
        }
    }
}
