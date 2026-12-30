package com.lesha_top1972.basedefense.client.skill;

import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/** Package bridge compiled only for the offline studio. */
public final class StageAccess {
    private StageAccess() {}
    public static float[] arm(Matrix3f torso, Vector3f shoulder, Vector3f grip, int sign, float roll) {
        return arm(torso,shoulder,grip,sign,roll,0);
    }
    public static float[] arm(Matrix3f torso,Vector3f shoulder,Vector3f grip,int sign,float roll,float elbow){
        var a=new BlockyArm.Sol();
        SkillRig.WeaponArms.solve(null,a,torso,shoulder,grip,sign,roll,elbow);
        if(!a.valid) throw new IllegalStateException("arm solver");
        return new float[]{a.s.x,a.s.y,a.s.z,a.e.x,a.e.y,a.e.z,a.t.x,a.t.y,a.t.z,
                a.side.x,a.side.y,a.side.z,a.foreSide.x,a.foreSide.y,a.foreSide.z};
    }

    public static double[] storm(float t,Vec3d actor,Vec3d past,Vec3d foe,int side,float yaw){
        var f=TigerCamera.storm(t,0,side,0,actor,foe,TigerCamera.lag(actor,foe,past.add(foe).multiply(.5)),
                1.8,.6,Math.tan(Math.toRadians(35)),16./9,1);
        var view=TigerCamera.transition(f,t,actor.add(0,1.62,0),yaw,0,1.15f,true,120);
        var p=view.pivot();
        return new double[]{p.x,p.z,p.y,view.yaw(),view.pitch(),view.distance()};
    }
    public static double[] ring(float t,Vec3d actor,Vec3d past,Vec3d foe,int side){
        var f=TigerCamera.ring(t,0,side,0,actor,foe,TigerCamera.lag(actor,foe,past.add(foe).multiply(.5)),
                1.8,.6,Math.tan(Math.toRadians(35)),16./9,1);
        var view=TigerCamera.transition(f,t,actor.add(0,1.62,0),0,0,1.15f,true,86);
        var p=view.pivot();
        return new double[]{p.x,p.z,p.y,view.yaw(),view.pitch(),view.distance()};
    }
    public static double[] camera(float t,Vec3d actor,Vec3d past,Vec3d foe,int side,float yaw,boolean rift){
        var f=rift?TigerCamera.rift(t,0,side,0,actor,foe,TigerCamera.lag(actor,foe,past.add(foe).multiply(.5)),
                1.8,.6,Math.tan(Math.toRadians(35)),16./9,1):TigerCamera.severance(t,0,side,0,actor,foe,TigerCamera.lag(actor,foe,past.add(foe).multiply(.5)),
                1.8,.6,Math.tan(Math.toRadians(35)),16./9,1);
        var view=TigerCamera.transition(f,t,actor.add(0,1.62,0),yaw,0,1.15f,true,rift?com.lesha_top1972.basedefense.skill.SeveranceSequence.RIFT_LENGTH:85);
        var p=view.pivot();
        return new double[]{p.x,p.z,p.y,view.yaw(),view.pitch(),view.distance()};
    }
}
