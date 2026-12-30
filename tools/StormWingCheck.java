package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.skill.Skill;
import com.lesha_top1972.basedefense.skill.StormWing;
import static com.lesha_top1972.basedefense.skill.SkillTimeline.STORM;

public final class StormWingCheck {
    static void check(boolean ok,String label){
        if(!ok)throw new AssertionError(label);
    }
    public static void main(String[] args){
        for(int sd=-100;sd<=100;sd++)
            check(Math.abs(3*StormWing.damage(sd)-30-.5*Math.max(0,sd))<.00001,"spirit "+sd);
        check(Skill.STORM_WING.spiritOnUse==0 && Skill.STORM_WING.cooldown==500,"cost");
        check(Skill.byOrdinal(5)==Skill.METAL_RING && Skill.byId("storm_wing")==Skill.STORM_WING,"ids");
        // Unobstructed, stationary enemy. Model distance from the near face.
        double gap=1.782+StormWing.COAST;
        for(int t=58;t<=94;t++){
            double step=StormWing.stride(t,gap);
            gap-=step;
            if(t==60)check(Math.abs(gap-1.61)<.001,"wheel reach");
            if(t==78)check(gap>3.2 && gap<=3.36,"rebound");
            if(t==94)check(step>.75 && Math.abs(gap-1.76)<.001,"final burst");
        }
        check(StormWing.stride(76,4)==0 && StormWing.stride(94,.7)==0,"range limits");
        check(StormWing.pivot(24)==0 && StormWing.pivot(30)==180,"pivot");
        var hits=STORM.start();
        for(int t=0;t<STORM.duration();t++){
            int expected=t==18?0:t==60?1:t==94?2:-1;
            check(hits.poll(t)==expected && hits.poll(t)==-1,"contact "+t);
        }
        for(float armor:new float[]{0,.55f})for(int frame=0;frame<=1200;frame++){
            float t=frame/10f;
            var v=StormMotion.pose(t);
            var legs=KatanaMotion.step(v[12],1,0,1,false);
            var r=StormMotion.rig(v,12+legs.drop(),0,armor,t);
            check(r.rear().distance(r.point(v[10]))<.001,"rear grip "+t);
            if(StormMotion.release(t)==0)check(r.lead().distance(r.point(v[10]+v[9]))<.001,"guide "+t);
            var tip=r.point(SpearMotion.LENGTH);
            check(Math.max(tip.y,r.butt().y)<24+16*StormMotion.lift(t),"floor "+t);
            if(t==60 || t==94)check(Math.abs(tip.x)<3,"aim "+t);
        }
        System.out.println("Storm Wing timing, damage, shaft, grips and floor OK");
    }
}
