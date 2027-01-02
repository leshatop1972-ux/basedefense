package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.skill.*;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/** Run on the named client classpath. No Minecraft instance or network needed. */
public class HandComboCheck {
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    public static void main(String[] args){
        verify(Skill.FAULT_BEAT,300,20,4,9,22);
        verify(Skill.FOURTH_ECHO,500,32,4,8,18,31,64);
        verify(Skill.UNDERTOW,400,24,0,11,29);
        System.out.println("Hand combos: 8 contacts, cooldowns, statuses, IK and both camera sides OK");
    }
    private static void verify(Skill skill,int cd,int damage,int tremor,int... hits){
        var combo=skill.hands;
        var score=new Score(skill);
        check(skill.holdsStance() && skill.spiritOnUse==0 && skill.cooldown==cd,skill.id);
        check(java.util.Arrays.equals(hits,score.hits) && combo.clock.duration()==skill.duration,"clock");
        for(int i=0;i<hits.length;i++){
            double start=combo.gap(i);
            for(double initial:new double[]{start,i==0?4.2:1.82}){
                double distance=initial,peak=0,drive=0;
                for(int left=i==0?7:Math.min(hits[i]-hits[i-1]-1,18);left>0;left--){
                    double step=combo.stride(i,left,distance);
                    check(Double.isFinite(step) && Math.abs(step)<=1.55,"step cap");
                    distance-=step;
                    check(distance>=start-.001,"overshoot");
                    peak=Math.max(peak,distance-start);
                    if(left==2 || left==3)drive+=step;
                }
                check(Math.abs(distance-start)<.001 && peak>=.45 && drive>.75*peak,"dash");
            }
            float[] wind=HandMotion.sample(combo,hits[i]-3);
            check(Math.abs(wind[2])>=40 && wind[combo.right(i)?12:15]>=0,"windup");
            float[] contact=HandMotion.sample(combo,hits[i]);
            float[] hold=HandMotion.sample(combo,hits[i]+.375f);
            check(java.util.Arrays.equals(contact,hold),"contact hold");
        }
        var cursor=combo.clock.start();
        int count=0;
        for(int tick=0;tick<=skill.duration;tick++){
            int i=cursor.poll(tick);
            if(i<0)continue;
            check(i==count++ && tick==hits[i] && cursor.poll(tick)<0,"duplicate");
            check(combo.provoke(i)==(skill==Skill.FOURTH_ECHO && i==3),"provocation");
            check(combo.vulnerability(i)==(skill==Skill.UNDERTOW && i==1?2:0),"vulnerability");
        }
        check(count==hits.length && count*combo.damage==damage && count*combo.tremor==tremor,"total");
        for(float t=0;t<=skill.duration;t+=.125f){
            float[] k=HandMotion.sample(combo,t);
            float rad=(float)Math.PI/180;
            var chest=new Matrix3f().rotateZ(k[3]*rad).rotateY(k[2]*rad).rotateX(k[1]*rad);
            var neck=chest.transform(new Vector3f(0,-12,0)).add(0,12+k[4],k[5]);
            var st=new SkillRig.St();
            HandMotion.fists(st,chest,neck,k,1,score,t);
            for(var arm:new BlockyArm.Sol[]{st.r,st.l}){
                check(arm.valid && arm.t.isFinite() && arm.side.isFinite(),"arm");
                check(Math.abs(arm.e.distance(arm.s)-4)<.001 && Math.abs(arm.e.distance(arm.t)-6)<.001,"length");
            }
            for(int i=0;i<hits.length;i++)if(t==hits[i]){
                var fist=(combo.right(i)?st.r:st.l).t;
                check(Math.abs(fist.x/16)<.1,"centre");
                check(Math.abs(1.5-fist.y/16-combo.height(i))<.04,"height");
                double overlap=-fist.z/16-combo.gap(i);
                check(overlap>0 && overlap<.13,"reach");
            }
            for(int side:new int[]{-1,1}){
                var camera=TigerCamera.hands(combo,t,0,side,0,Vec3d.ZERO,new Vec3d(0,0,1.3),Vec3d.ZERO,
                        1.9,.6,.7,16./9,1);
                check(Float.isFinite(camera.yaw()) && camera.distance()>1 && camera.distance()<6,"camera");
            }
        }
    }
}
