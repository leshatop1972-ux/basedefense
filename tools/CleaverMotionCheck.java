package com.lesha_top1972.basedefense.client.weapon;

import org.joml.Vector3f;
import com.lesha_top1972.basedefense.client.weapon.fp.ArmRig;
import static com.lesha_top1972.basedefense.client.weapon.CleaverMotion.*;
import static com.lesha_top1972.basedefense.weapon.CleaverTimings.*;

/** Pose and centreline checks. Armour is a clearance envelope, not a rendered mesh. */
public final class CleaverMotionCheck {
    private static void check(boolean ok,String msg) {
        if(!ok) throw new AssertionError(msg);
    }

    private static Rig checkPose(float[] v,float armor,float load) {
        Rig r=solve(v,12,0,armor,0,load);
        check(r.orientation().isFinite() && r.grip().isFinite() && r.support().isFinite(),"invalid");
        check(r.right().distance(r.grip())<9.4 && r.left().distance(r.support())<9.4,"arm reach");
        if(v[11]==1) {
            Vector3f two=r.orientation().transform(new Vector3f(0,-4.3f,0)).add(r.grip());
            check(two.distance(r.support())<1.05f,"support palm");
        }
        for(float u=-4.3f;u<=21.5f;u+=.25f) {
            Vector3f b=r.orientation().transform(new Vector3f(0,u,0)).add(r.grip()).sub(r.neck());
            check(b.y>=0 || b.y< -9 || Math.abs(b.x)>5 || Math.abs(b.z)>5,"helmet");
            r.chest().transformTranspose(b);
            check(b.y<=0 || b.y>=12 || Math.abs(b.x)>5 || Math.abs(b.z)>3,"chest");
        }
        return r;
    }

    public static void main(String[] args) {
        int[][] hits={{N_HIT[0]},{N_HIT[1]},{N_HIT[2]},{B_HIT[0]},{B_HIT[1]},{B_HIT[2]},
                {S1_BLAST},{S2_CUTS[0],S2_CUTS[1],S2_CUTS[2],S2_SMASH},{}};
        for (int k=0;k<6;k++) {
            int contact=hits[k][0];
            check(phase(k,contact)==contact,"contact clock");
            float last=0;
            for (int j=1;j<=3000;j++) {
                float t=j*.01f;
                float current=phase(k,t);
                check(current>last && current-last<.02f,"cut clock");
                last=current;
            }
        }
        var here=new TrailRoot(net.minecraft.util.math.Vec3d.ZERO,0);
        var moved=new TrailRoot(new net.minecraft.util.math.Vec3d(0,0,1.875),90);
        check(here.relative(new Vector3f(0,0,-2),moved).length()<.001f,"fixed tip during dash and turn");
        float lastPhase=0;
        for(int j=1;j<=com.lesha_top1972.basedefense.skill.TestSequence.LENGTH*100;j++) {
            float t=j*.01f;
            float phase=TestMotion.phase(t);
            check(phase>lastPhase && phase-lastPhase<.02f,"swing clock");
            lastPhase=phase;
            float[] camera=TestMotion.camera(t);
            check(camera[1]>=-.45f && camera[1]<=0 && Math.abs(camera[5])<=10,"eye bounds");
        }
        for(int i=0;i<5;i++) {
            float hit=com.lesha_top1972.basedefense.skill.TestSequence.hit(i);
            float[] c=TestMotion.camera(hit);
            check(TestMotion.phase(hit)==hit && TestMotion.phase(hit+.5f)-hit<.1f,"contact hold");
            check(Math.abs(c[3])+Math.abs(c[4])+Math.abs(c[5])<.001f && c[6]>=8,"contact framing");
            check(TestMotion.camera(hit-2)[1]!=c[1],"camera travel");
        }
        var pose=new com.lesha_top1972.basedefense.client.weapon.fp.FpAnim.Pose();
        for(boolean right:new boolean[]{true,false}) {
            Vector3f elbow=null;
            for(int j=0;j<=com.lesha_top1972.basedefense.skill.TestSequence.LENGTH*100;j++) {
                TestMotion.view(pose,j*.01f);
                var arm=ArmRig.solve(right?pose.ar:pose.al,right?pose.g:pose.lp,
                        right?pose.q.transform(new Vector3f(ArmRig.H0)):pose.la,
                        new Vector3f(right?CleaverKeys.FP_POLE_R:CleaverKeys.FP_POLE_L),
                        .94f/16,CleaverKeys.FP_ARM_LEN,pose.q.transform(new Vector3f(0,1,0)),new ArmRig.Sol());
                check(arm.k<1.15f && arm.e.isFinite(),"first person reach");
                if(elbow!=null) check(elbow.distance(arm.e)<.04f,"elbow reversal");
                elbow=arm.e;
            }
        }
        for(float armor:new float[]{0,.75f}) {
            Rig previous=null;
            for(int j=0;j<=com.lesha_top1972.basedefense.skill.TestSequence.LENGTH*100;j++){
                float t=j*.01f;
                try {
                    Rig rig=counterbalance(checkPose(TestMotion.body(t),armor,0),t);
                    check(rig.left().distance(rig.support())<9.4f,"free hand reach");
                    check(rig.support().distance(rig.grip())>3.1f,"hands overlap");
                    if(previous!=null)check(previous.support().distance(rig.support())<.35f,"support snap");
                    var actual=sampleTest(com.lesha_top1972.basedefense.client.skill.Score.live(
                            com.lesha_top1972.basedefense.skill.Skill.STRENGTH_TEST),t,armor>0);
                    check(edge(actual,1).y>0,"blade through floor");
                    check(actual.rig().support().distance(actual.rig().grip())>3.1f,"actual hand spacing");
                    TestMotion.view(pose,t);
                    check(pose.g.isFinite() && pose.q.isFinite() && pose.lp.isFinite(),"view");
                    if(previous!=null){
                        check(previous.grip().distance(rig.grip())<.24f,"grip snap");
                        check(Math.abs(previous.orientation().dot(rig.orientation()))>.997f,"flip");
                    }
                    previous=rig;
                } catch(AssertionError e) {throw new AssertionError("strength test tick "+t,e);}
            }
            for(int i=0;i<5;i++){
                float t=com.lesha_top1972.basedefense.skill.TestSequence.hit(i);
                var r=checkPose(TestMotion.body(t),armor,0);
                check(r.orientation().transform(new Vector3f(0,1,0)).z<-.94,"test contact");
            }
            for(int k=0;k<hits.length;k++) {
                Rig prev=null;
                for(int i=0;i<=6800;i++) {
                    float t=i*.01f;
                    try {
                        Rig r=checkPose(sample(k,t,null,0,0),armor,k==8?load(t):0);
                        if(prev!=null) {
                            check(prev.grip().distance(r.grip())<.24f,"grip snap");
                            check(Math.abs(prev.orientation().dot(r.orientation()))>.997f,"flip");
                        }
                        if(k==8 && i==100*RELOAD_LOAD) {
                            Vector3f port=r.orientation().transform(new Vector3f(-2.834f,-.18f,1.116f).mul(SIZE)).add(r.grip());
                            check(port.distance(r.support())<.1,"loader alignment");
                        }
                        prev=r;
                    } catch(AssertionError e) {throw new AssertionError("clip "+k+" tick "+t,e);}
                }
                for(int t:hits[k]) {
                    Rig r=checkPose(sample(k,t,null,0,0),armor,0);
                    check(r.orientation().transform(new Vector3f(0,1,0)).z<-.94,"contact direction");
                }
            }
            for(int k:new int[]{0,1,3,4}) for(int next:new int[]{k%3+1,k%3+4}) {
                for(int gap=k<3?9:11;gap<=18;gap++) {
                    float[] entry=sample(k,gap,null,0,0);
                    for(int j=0;j<=100;j++) {
                        try {checkPose(sample(next,j*.02f,entry,0,0),armor,0);}
                        catch(AssertionError e) {throw new AssertionError(k+" -> "+next+" gap="+gap+" step="+j,e);}
                    }
                }
            }
            for(int j=0;j<=100;j++) {
                checkPose(sample(-1,0,null,j*.01f,0),armor,0);
                checkPose(sample(-1,0,null,0,j*.01f),armor,0);
            }
        }
        System.out.println("Cleaver motion checks passed");
    }
}
