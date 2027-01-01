package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.client.skill.SkillRig;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.EquipmentSlot;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;
import static com.lesha_top1972.basedefense.client.weapon.HammerTracks.*;

/** Alternating supports. Boot positions are offsets within the rendered figure, never
 * player coordinates. Turning a foot does not turn the camera or move the hit box. */
final class HammerFootwork {
    private HammerFootwork(){}
    // x and z are relative to the hip pivot, y is measured upwards from the ground.
    record Foot(float x,float lift,float z,float heading,float toe){}
    record Pair(Foot front,Foot back){}
    static Pair solve(HammerMotion.Frame f,int stage,float t){
        var v=f.keys();
        float load=f.plant();
        float spread=10*f.legs().roll();
        float stride=10*(float)Math.sin(f.legs().angle());
        float heel=load*v[HEEL];
        float s=f.lift();
        float lead=0,trail=0,brace=0,roll=0,frontToe=0;
        // Knees rise at different times. A foot slides only during its lifted step.
        switch(stage){
            case RingMotion.TRACK -> {
                t=RingMotion.score(t);
                lead=pulse(t,11,16,19)+.57f*pulse(t,44,47,51)+pulse(t,57,61,63.6f);
                trail=pulse(t,30,35,39)+.58f*pulse(t,49,52,56);
                brace=pulse(t,15,20,26)-pulse(t,38,44,49)+pulse(t,60,64,74);
                roll=pulse(t,17,22,29)-pulse(t,41,46,52)+pulse(t,61,66,75);
                frontToe=-.16f*lead;
            }
            case 0 -> {
                lead=pulse(t,1.5f,4.2f,6.35f);
                brace=pulse(t,4.5f,6.6f,10.7f);
                roll=pulse(t,5.8f,8.5f,11.8f);
            }
            case 1 -> {
                trail=pulse(t,1.7f,3.38f,5.27f);
                brace=-pulse(t,3.8f,6.38f,11.4f);
                roll=-pulse(t,5.15f,7.28f,10.95f);
                lead=pulse(t,6.74f,8.9f,11.7f)*.42f;
            }
            case 2 -> {
                trail=pulse(t,2.4f,5.58f,10.2f);
                lead=pulse(t,6.09f,8.39f,10.63f);
                brace=pulse(t,8.97f,10.75f,15.8f);
                roll=pulse(t,7.31f,9.65f,13.8f);
                frontToe=-.18f*lead;
            }
            case 3 -> {
                trail=pulse(t,1.4f,3.84f,5.7f)*.61f+pulse(t,6.6f,12.3f,15.78f)*.91f;
                lead=pulse(t,7.13f,10.44f,14.84f);
                brace=pulse(t,12.5f,15.06f,20.6f);
                roll=pulse(t,11.65f,14.4f,18.75f);
                frontToe=-.27f*lead+.1f*pulse(t,14.82f,15.5f,16.1f);
            }
        }
        lead*=load;trail*=load;brace*=load;roll*=load;
        float twist=v[TWIST]*DEG*load;
        // In a low stance the hips travel forward over the plant. Keep the back heel
        // behind but never ask either shin for extra length to span that travel.
        float drift=f.depth()*load*.28f;
        float frontZ=-stride-drift-1.25f*lead-2.55f*s;
        float rearZ=stride-drift-.52f*trail+1.32f*s;
        float frontY=lead*1.41f+s*3.55f;
        float rearY=heel+trail*1.74f+s*1.64f;
        return new Pair(new Foot(spread+brace*.24f,frontY,frontZ,
                        -.095f+twist*.17f+roll*.32f,frontToe-.12f*lead),
                new Foot(-spread-.43f*trail,rearY,rearZ,
                        .135f+twist*.26f-roll*.22f,.14f*heel+.15f*trail+.32f*s));
    }

    static void apply(HammerClient.State st,PlayerEntityModel<?> model,AbstractClientPlayerEntity p){
        var frame=st.frame;
        float t=HammerMotion.time(st.stage,st.ageAtRender,st.contact);
        var feet=solve(frame,st.input.stage(),t);
        // Dyes, trims and glint stay on vanilla limb axes when either armour slot
        // covers the joint. Blend to the walking gait rather than freezing a stride.
        boolean skin=frame.plant()>.001f && !p.isInSneakingPose()
                && p.getEquippedStack(EquipmentSlot.LEGS).isEmpty()
                && p.getEquippedStack(EquipmentSlot.FEET).isEmpty();
        st.arms.articulated(model,skin?place(model.leftLeg,frame,feet.front,true):null,
                skin?place(model.rightLeg,frame,feet.back,true):null);
        if(!skin){
            place(model.leftLeg,frame,feet.front,false);
            place(model.rightLeg,frame,feet.back,false);
        }
        model.leftPants.copyTransform(model.leftLeg);
        model.rightPants.copyTransform(model.rightLeg);
    }

    private static SkillRig.LegPose place(ModelPart leg,HammerMotion.Frame f,Foot foot,boolean skin){
        float load=f.plant();
        float contact=1-f.legs().gait();
        float y=f.hip();
        float z=f.depth();
        float basePitch=leg.pitch;
        float yaw=leg.yaw*(1-contact)+foot.heading*contact;
        float restSide=leg.pivotX<0?1:-1;
        float restPitch=restSide*f.legs().angle();
        float restRoll=restSide*f.legs().roll();
        var hip=new Vector3f(leg.pivotX,y,z);
        var neutral=new Matrix3f().rotateZ(restRoll).rotateY(leg.yaw).rotateX(basePitch+restPitch);
        var delta=neutral.transform(new Vector3f(0,10,0));
        var reach=new Vector3f(foot.x,22-y-foot.lift,foot.z);
        if(reach.lengthSquared()>100)reach.normalize(10);
        delta.lerp(reach,load);
        leg.setPivot(hip.x,hip.y,hip.z);
        if(skin){
            var ankle=new Vector3f(delta).add(hip);
            var toe=new Matrix3f().rotateY(foot.heading).rotateX(foot.toe);
            var down=neutral.transform(new Vector3f(0,1,0)).lerp(toe.transform(new Vector3f(0,1,0)),load).normalize();
            var side=neutral.transform(new Vector3f(1,0,0)).lerp(toe.transform(new Vector3f(1,0,0)),load);
            side.fma(-side.dot(down),down).normalize();
            // Lift the ankle by the toe radius so the lower edge doesn't enter the floor.
            float low=2*(down.y+Math.abs(side.y)+Math.abs(new Vector3f(down).cross(side).y));
            ankle.y-=Math.max(0,ankle.y+low-24)*load;
            return new SkillRig.LegPose(hip,ankle,side,down,load);
        }
        if(load<.001f){
            leg.setAngles(basePitch+restPitch,leg.yaw,restRoll);
            return null;
        }
        // Rz Ry Rx maps local Y (vanilla's straight boot) onto the ankle direction.
        float sin=Math.max(-.974f,Math.min(.974f,delta.z/(delta.length()*(float)Math.cos(yaw))));
        float pitch=(float)Math.asin(sin);
        float roll=(float)(Math.atan2(Math.sin(yaw)*sin,Math.cos(pitch))-Math.atan2(delta.x,delta.y));
        leg.setAngles(pitch,yaw,roll);
        float vertical=(float)Math.cos(pitch)*(float)Math.cos(roll)+(float)Math.sin(roll)*(float)Math.sin(yaw)*sin;
        float radius=2*(float)Math.sqrt(Math.max(0,1-vertical*vertical));
        float height=24-y-radius-foot.lift;
        leg.yScale=1+load*(Math.max(.84f,Math.min(1,height/(12*Math.max(.35f,vertical))))-1);
        return null;
    }
}
