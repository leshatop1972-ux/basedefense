package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.skill.*;
import com.lesha_top1972.basedefense.weapon.SpearSequence;
import static com.lesha_top1972.basedefense.skill.WeaponTempo.*;
import static com.lesha_top1972.basedefense.skill.Skill.*;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;

public final class WeaponLinkCheck {
    private static void check(boolean ok,String why) {
        if(!ok)throw new AssertionError(why);
    }
    private static void clock(Skill skill,SkillTimeline timeline,int... hits) {
        var cursor=timeline.start();
        int count=0;
        for(int t=0;t<=duration(skill);t++){
            int key=Math.round(score(skill,t));
            int i=cursor.poll(key);
            if(i>=0){
                check(hits[count++]==t && key==timeline.hit(i),"wrong contact "+skill+" "+i);
                check(cursor.poll(key)<0,"stacked hits");
            }
            check(accepts(skill,t)==(t>=next(skill)-5 && t<duration(skill)),"buffer");
        }
        check(count==timeline.count() && hits[count-1]<next(skill),"clipped final");
        check(score(skill,duration(skill))==timeline.duration(),"end");
        for(int i=1;i<=duration(skill)*60;i++){
            float t=i/60f;
            check(score(skill,t)>score(skill,t-1/60f),"clock reversal");
        }
    }
    private static void exact(Skill skill,int start,int end){
        int seen=0;
        for(int t=0;t<duration(skill);t++){
            float key=score(skill,t);
            if(Math.abs(key-(start+seen))<.001f)seen++;
        }
        check(seen>=end-start+1,"lost step "+skill+" "+start);
    }
    private static void same(float[] a,float[] b){
        check(a.length==b.length,"pose format");
        for(int j=1;j<a.length;j++)check(Math.abs(a[j]-b[j])<.001f,"jump "+j);
    }
    public static void main(String[] args){
        clock(SEVERANCE,SeveranceSequence.TIMELINE,17,23,29,35,41,48,54,60,66,72);
        clock(SPACE_RIFT,SeveranceSequence.RIFT,47);
        clock(STORM_WING,SkillTimeline.STORM,13,45,73);
        clock(STRENGTH_TEST,TestSequence.TIMELINE,28,42,54,78,114);
        check(RiftMotion.frame(score(SPACE_RIFT,next(SPACE_RIFT)))>=62,"scabbard still overhead");
        check(StormMotion.release(score(STORM_WING,next(STORM_WING)))==0,"support hand not attached");
        exact(SPACE_RIFT,21,22);
        exact(SPACE_RIFT,45,45);
        exact(STORM_WING,15,32);
        exact(STORM_WING,58,79);
        exact(STORM_WING,92,94);
        for(int i=0;i<5;i++)exact(STRENGTH_TEST,TestSequence.launch(i),TestSequence.hit(i));
        for(int back:new int[]{TestSequence.BACK_A,TestSequence.BACK_B,TestSequence.BACK_C,TestSequence.REBRACE})
            exact(STRENGTH_TEST,back,back+TestSequence.retreatTicks(back)-1);
        for(int stage=0;stage<10;stage++){
            var from=SpearMotion.pose(stage,SpearSequence.beat(stage).next(),null,0,0,0,0);
            var start=StormMotion.pose(0);
            WeaponTransfer.sweep(start,from,0);
            same(start,from);
            var exit=StormMotion.pose(score(STORM_WING,next(STORM_WING)));
            same(SpearMotion.pose(stage,0,exit,0,0,0,0),exit);
        }
        for(int stage=0;stage<6;stage++){
            var from=CleaverMotion.sample(stage,stage%3==2?12:stage>=3?11:9,null,0,0);
            var start=TestMotion.body(0);
            WeaponTransfer.load(start,from,0);
            same(start,from);
            var exit=TestMotion.body(score(STRENGTH_TEST,next(STRENGTH_TEST)));
            same(CleaverMotion.sample(0,0,exit,0,0),exit);
        }
        for(int stage=0;stage<3;stage++){
            var from=perform(stage,stage==2?14:6,returnAt(stage),null,0,0,0,0,0);
            for(boolean rift:new boolean[]{false,true}){
                var start=rift?RiftMotion.pose(0,CutDirection.LIVE):SeveranceMotion.pose(0);
                WeaponTransfer.draw(start,from,0);
                same(start,from);
                var exit=rift?RiftMotion.pose(RiftMotion.frame(score(SPACE_RIFT,next(SPACE_RIFT))),CutDirection.LIVE):SeveranceMotion.pose(next(SEVERANCE));
                same(perform(0,0,returnAt(0),exit,0,0,0,0,0),exit);
            }
        }
        for(int side:new int[]{-1,1})for(boolean rift:new boolean[]{false,true}){
            Skill skill=rift?SPACE_RIFT:SEVERANCE;
            float yaw=0;
            for(int i=0;i<=next(skill);i++){
                float key=score(skill,i);
                float heading=returnYaw(rift,key,0,yaw,i%2==0?179:181,side);
                check(Math.abs(heading-yaw)<=32,"abrupt pivot");
                if(key<=(rift?79:72))check(heading==0,"premature turn");
                yaw=heading;
            }
            check(Math.abs(Math.abs(yaw)-180)<2,"follow facing away");
        }
        for(Skill s:new Skill[]{Skill.BLOCK,BLOCK_TREMOR,METAL_RING})
            check(!accepts(s,0) && duration(s)==s.duration,"unrelated skill");
        System.out.println("Weapon links: 22 entries, 4 recoveries, 19 contacts and movement windows OK");
    }
}
