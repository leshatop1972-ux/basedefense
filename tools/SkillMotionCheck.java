package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.skill.SkillTimeline;
import com.lesha_top1972.basedefense.skill.Skill;
import com.lesha_top1972.basedefense.skill.TestSequence;
import org.joml.Vector3f;
import net.minecraft.util.math.Vec3d;

/**
 * Headless regression checks. Compile and run with the Loom client runtime
 * classpath, including compiled main and client classes. No world required.
 */
public final class SkillMotionCheck {
    private static void require(boolean valid, String name) {
        if (!valid) throw new AssertionError(name);
    }

    private static void arm(int sign, float scale) {
        Vector3f shoulder = new Vector3f();
        Vector3f forward = new Vector3f(0,0,-1);
        Vector3f outer = new Vector3f(sign,0,0);
        Vector3f pole = new Vector3f(.45f*sign,1,-.15f);
        Vector3f previous = null;
        // Move straight through alignment with the elbow hint, at maximum
        // twist. A projected pole alone flips at the midpoint.
        for (int i=-500; i<=500; i++) {
            Vector3f tip = new Vector3f(pole).add(sign*i*.001f,0,0).normalize().mul(6*scale);
            BlockyArm.Sol arm = new BlockyArm.Sol();
            arm.wrist = sign*3f;
            BlockyArm.solve(shoulder,tip,pole,forward,outer,scale,1,arm);
            require(arm.valid, "non-finite solution");
            Vector3f upper = new Vector3f(arm.e).sub(arm.s);
            Vector3f lower = new Vector3f(arm.t).sub(arm.e);
            require(Math.abs(upper.length()-4*scale)<.0001f, "upper arm length");
            require(Math.abs(lower.length()-6*scale)<.0001f, "forearm length");
            upper.normalize();
            lower.normalize();
            require(Math.abs(upper.dot(arm.side))<.0001f, "shoulder shear");
            require(Math.abs(lower.dot(arm.foreSide))<.0001f, "forearm shear");
            Vector3f untwisted = new org.joml.Quaternionf().rotationTo(upper,lower)
                    .transform(new Vector3f(arm.side));
            require(untwisted.angle(arm.foreSide)<=BlockyArm.MAX_ROLL+.001f, "wrist roll");
            if (previous!=null) require(previous.dot(arm.foreSide)>.999f, "pole flip");
            previous = arm.foreSide;
        }
        for (float length : new float[]{0,.001f,1,9,10,100}) {
            var result = BlockyArm.solve(shoulder,new Vector3f(0,0,-length*scale),pole,
                    forward,outer,scale,1,new BlockyArm.Sol());
            require(result.valid, "unreachable goal");
            require(result.e.angle(new Vector3f(result.t).sub(result.e))<=BlockyArm.MAX_FLEX+.001, "flex");
        }
    }

    private static void firstPerson(float confirmed) {
        float unit=SkillRigKeys.FP_UNIT, lm=SkillRigKeys.FP_LM, tip=SkillRigKeys.TIP*unit*lm;
        Vector3f forward=new Vector3f(0,0,-1);
        BlockyArm.Sol[] prev=new BlockyArm.Sol[2];
        for (int i=0;i<=3600;i++) {
            float clock=i*.01f, t=Motion.contactTime(clock,confirmed);
            float kick=Motion.IMPACT.at(Motion.contactAge(clock,confirmed));
            if (confirmed<0 || clock<Math.max(confirmed,17)) require(kick==0,"unconfirmed kick");
            float[] pose=Motion.sample(SkillRigKeys.FP,1,t,18);
            Vector3f right=new Vector3f(SkillRigKeys.FP_ANCHOR_R), left=new Vector3f(SkillRigKeys.FP_ANCHOR_L);
            Vector3f pole=new Vector3f(SkillRigKeys.FP_POLE_R);
            Vector3f fist=new Vector3f(pose).fma(tip,new Vector3f(pose[3],pose[4],pose[5]).normalize());
            Vector3f guard=new Vector3f(pose[9],pose[10],pose[11]).fma(tip,new Vector3f(pose[12],pose[13],pose[14]).normalize());
            ArmPath.counter(t,1,kick,right,pole,fist,left,guard);
            for (int n=0;n<2;n++) {
                Vector3f anchor=n==0?right:left, goal=n==0?fist:guard;
                ArmPath.soften(anchor,goal,unit,lm);
                var sol=new BlockyArm.Sol();
                if (n==0) sol.wrist=-Motion.WRIST.at(t);
                BlockyArm.solve(anchor,goal,n==0?pole:new Vector3f(SkillRigKeys.FP_POLE_L),
                        forward,new Vector3f(n==0?1:-1,0,0),unit,lm,sol);
                require(sol.valid && sol.t.z<-.2f,"camera plane");
                if (i>0) {
                    require(prev[n].foreSide.dot(sol.foreSide)>.998f,"counter twist");
                    require(prev[n].e.distance(sol.e)<.012f,"counter elbow snap");
                }
                prev[n]=sol;
                float x=.5f-sol.t.x/(2.49f*sol.t.z), y=.5f+sol.t.y/(1.4f*sol.t.z);
                // Approximate tip projection at 70 degrees vertical, 16:9, before view bob.
                if (n==0 && i>=800 && i<=1700) {
                    require(x>.5f && x<.85f && y>.25f && y<.55f,"fist outside loaded arc");
                    if (i==1500) require(x>.72f && y<.45f,"high windup");
                    if (i==1700) require(x<.59f && y>.44f,"contact near crosshair");
                }
                if (n==1 && i>=500 && i<=1400) require(x<.44f,"guard covers target");
            }
        }
    }

    public static void main(String[] args) {
        for (Skill skill : Skill.values()) {
            require(skill.cooldownTicks(true)==20 && skill.cooldownTicks(false)==skill.cooldown, "fast cooldown");
        }
        var owner = new java.util.UUID(1,2);
        var helper = new java.util.UUID(3,4);
        var cameraScore=new Score(Skill.STRENGTH_TEST);
        var foe=new Vec3d(0,0,5.7);
        var eye=new Vec3d(0,1.62,0);
        for(int side:new int[]{1,-1}){
            float previousYaw=0;
            for(int tick=0;tick<=850;tick++){
                float t=tick*.1f;
                var actor=new Vec3d(0,0,t<17 || t>=48?0:7.8);
                var frame=TigerCamera.severance(t,0,side,0,actor,foe,Vec3d.ZERO,2,.6,.7,1.78,1);
                require(frame.yaw()*side>=50 && frame.yaw()*side<=110,"cut camera side");
                require(tick==0 || Math.abs(previousYaw-frame.yaw())<1,"cut camera pan at "+t);
                previousYaw=frame.yaw();
                var calm=TigerCamera.severance(t,0,side,0,actor,foe,eye,2,.6,.7,1.78,0);
                require(calm.yaw()==73*side && calm.pitch()==6,"cut camera reduced motion");
                var blend=TigerCamera.transition(frame,t,eye,0,3,4,true);
                if(tick==0 || tick==850)require(blend.pivot().equals(eye) && blend.distance()==4,"cut exit");
            }
            float prev=0;
            for(int tick=0;tick<=TestSequence.LENGTH*10;tick++){
                float t=tick*.1f;
                var shot=TigerCamera.compose(cameraScore,t,175,side,0,Vec3d.ZERO,foe,Vec3d.ZERO,2,.6,.7,1.78,1);
                require((shot.yaw()-175)*side>=50 && (shot.yaw()-175)*side<=95,"stable side");
                require(tick==0 || Math.abs(shot.yaw()-prev)<.6,"continuous pan");
                prev=shot.yaw();
                var cut=TigerCamera.transition(shot,t,eye,178,3,4);
                if(tick==0 || tick==TestSequence.LENGTH*10)
                    require(cut.pivot().equals(eye) && cut.yaw()==178 && cut.distance()==4,"camera return");
                var narrow=TigerCamera.compose(cameraScore,t,175,side,0,Vec3d.ZERO,foe,Vec3d.ZERO,5,2,.35,1,1);
                require(narrow.distance()>shot.distance(),"large target framing");
                var calm=TigerCamera.compose(cameraScore,t,175,side,0,Vec3d.ZERO,foe,eye,2,.6,.7,1.78,0);
                require(calm.yaw()==175+side*78 && calm.pitch()==5 && calm.distance()==7.3f,"calm view");
            }
        }
        require(TigerCamera.lag(Vec3d.ZERO,foe,new Vec3d(99,0,0)).length()<.721,"limited camera lag");
        for(int stage=0;stage<TestSequence.COUNT;stage++) {
            if(stage!=3) {
                var start=TigerSweep.point(stage,-1.4f,2.5f,0);
                var finish=TigerSweep.point(stage,1.4f,2.5f,0);
                require(start.distance(finish)>4.8f && TigerSweep.point(stage,0,2.5f,0).z>2.5f,"sweep span");
            }
            int length=TestSequence.hit(stage)-TestSequence.launch(stage);
            Vec3d from=new Vec3d(0,0,-3), axis=new Vec3d(0,0,1);
            double budget=7.6;
            for(int k=0;k<length;k++){
                var goal=new Vec3d(.13*k,1,.08*k);
                var step=TestSequence.pursue(from,goal,axis,stage,1.72,k,length,budget);
                require(step.y==0 && step.length()<=1.420001,"bounded pursuit");
                from=from.add(step);budget-=step.length();
                if(k==length-1)require(Math.abs(from.subtract(goal).horizontalLength()-1.72)<.001,"moving target");
            }
            require(TestSequence.pursue(from,axis.multiply(80),axis,stage,1.72,length-1,length,.2).length()<=.20001,"escape");
            require(TestSequence.poseTime(TestSequence.hit(stage))==new int[]{32,41,49,69,86}[stage],"pose alignment");
            require(length==(stage==1 || stage==2?5:6),"stride length");
            double previous=0;
            for(int j=0;j<length;j++) {
                double next=TestSequence.progress(j,length);
                require(next>previous && next-previous<.30,"continuous stride");
                previous=next;
            }
            require(previous==1 && TestSequence.progress(-1,length)==0,"arrival before contact");
        }
        require(TestSequence.playerDamage(9,owner,helper)==4.5f, "co-op damage");
        require(TestSequence.playerDamage(9,owner,new java.util.UUID(1,2))==9, "caster damage");
        require(TestSequence.playerDamage(9,null,helper)==9, "released target");
        require(TestSequence.playerDamage(9,owner,null)==9, "environmental damage");
        for (double y : new double[]{-.0784, 0, .35, .75, 1.8}) {
            Vec3d v = TestSequence.grounded(new Vec3d(1.6,y,-.83));
            require(v.x == 0 && v.z == 0 && v.y == Math.min(0,y), "cleaver brace");
            require(TestSequence.grounded(v.add(.1,.85,-.2)).equals(Vec3d.ZERO), "repeat launch");
        }
        for (int strength=0;strength<=25;strength++) for(int drum=0;drum<=6;drum++) {
            float scale=TestSequence.multiplier(strength,drum==6);
            var cursor=TestSequence.TIMELINE.start();
            int count=0;
            float sum=0;
            for (int tick=0;tick<TestSequence.LENGTH;tick++) {
                int hit=cursor.poll(tick);
                if(hit<0) continue;
                require(hit==count && tick==TestSequence.hit(hit) && TestSequence.launch(hit)<tick,"test timing");
                require(cursor.poll(tick)<0,"duplicate hit");
                sum+=TestSequence.damage(hit,scale);
                count++;
            }
            require(count==5 && Math.abs(sum-31*(1+.02*strength+(drum==6?.25:0)))<.0001,"test damage");
        }
        for (int sign : new int[]{-1,1}) {
            arm(sign,1);
            arm(sign,SkillRigKeys.FP_UNIT*SkillRigKeys.FP_LM);
        }
        for (float confirmation : new float[]{-1,16,17,18.5f,20}) firstPerson(confirmation);
        int contact = SkillTimeline.COUNTER.hit(0);
        require(Motion.LEAD_UP.at(15)>2 && Motion.LEAD_UP.at(contact)==0, "plant before contact");
        require(Motion.REAR_UP.at(contact)>0 && Motion.REAR_UP.at(22)==0, "rear recovery");
        require(Motion.BANK.at(7)<0 && Motion.BANK.at(19)>0, "weight transfer");
        require(Motion.FOLLOW.at(contact)==0 && Motion.FOLLOW.at(20)>0, "follow through");
        for (Motion.Track track : new Motion.Track[]{Motion.REAR, Motion.LEAD, Motion.REAR_UP,
                Motion.LEAD_UP, Motion.BANK, Motion.FOLLOW, Motion.DIP}) {
            require(track.at(-1)==0 && track.at(SkillTimeline.COUNTER.duration())==0, "reset");
        }
        SkillTimeline timeline = new SkillTimeline(55,3,5,12,20,28,33,35,37,39,41,43,45,47,49,52);
        var a = timeline.start();
        var b = timeline.start();
        require(a.poll(2)==-1 && a.poll(3)==0 && a.poll(3)==-1, "duplicate marker");
        for (int i=1; i<timeline.count(); i++) require(a.poll(54)==i, "skipped marker");
        require(a.poll(55)==-1 && b.poll(3)==0, "cast isolation");
        for (int confirmation=-1; confirmation<=240; confirmation++) {
            float previous = -1;
            for (int i=0; i<=3600; i++) {
                float t = i/100f;
                float sampled = Motion.contactTime(t,confirmation*.1f);
                require(sampled>=previous && sampled<=t+.0001f, "clock rewind");
                previous = sampled;
            }
        }
        System.out.println("Skill motion checks passed");
    }
}
