package com.lesha_top1972.basedefense.client.weapon;

import static com.lesha_top1972.basedefense.skill.SkillTimeline.*;
import com.lesha_top1972.basedefense.weapon.HammerSequence;

public final class MetalRingCheck {
    private static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    private static HammerMotion.Input input(int stage,float[] entry,float weight,float armor){
        return new HammerMotion.Input(stage,entry,weight,0,0,0,0,0,armor,true,false,12,0,-1,1);
    }
    private static void link(int from,int to,int t,float armor){
        var last=input(from,null,0,armor).frame(t);
        var next=input(to,HammerTracks.handoff(last.keys()),last.weight(),armor);
        var first=next.frame(0);
        check(first.inPlayer(first.body().head()).distance(last.inPlayer(last.body().head()))<.01f,
                "jump "+from+" at "+t);
        for(int i=0;i<=120;i++){
            var frame=next.frame(i/20f);
            var body=frame.body();
            check(body.lowest()-16*frame.lift()<24.06f,"floor during link "+from+" "+t+" "+i);
            check(body.right().distance(body.lead())<8.6f && body.left().distance(body.rear())<8.6f,"link reach");
        }
    }
    public static void main(String[] args){
        check(!ringFollow(45) && ringFollow(46) && RING_NEXT==52 && ringFollow(59) && !ringFollow(60),"window");
        var clock=new HammerSequence.Clock();
        check(clock.press(0),"open");
        clock.queueFallback();
        check(!clock.advance(11) && clock.advance(12) && !clock.advance(24),"single fallback");
        var cursor=RING.start();
        int count=0;
        for(int t=0;t<=RING.duration();t++){
            int i=cursor.poll(t);
            if(i>=0)check(i==count++ && t==RING.hit(i),"contact");
            check(cursor.poll(t)==-1,"duplicate");
        }
        check(count==3,"three contacts");
        for(float armor:new float[]{0,.6f}){
            for(var beat:HammerSequence.Beat.values()){
                for(int t=beat.next;t<beat.length;t++)link(beat.ordinal(),RingMotion.TRACK,t,armor);
            }
            for(int t=RING_NEXT;t<RING.duration();t++)
                link(RingMotion.TRACK,0,t,armor);
            var input=input(RingMotion.TRACK,null,0,armor);
            for(int j=0;j<=RING.duration()*20;j++){
                float t=j/20f;
                var f=input.frame(t);
                var b=f.body();
                check(b.lowest()-16*f.lift()<24.06f,"floor "+t);
                check(b.right().distance(b.lead())<8.6f && b.left().distance(b.rear())<8.6f,"reach "+t);
                check(Math.abs(b.lead().distance(b.rear())-f.keys()[HammerTracks.SPAN])<.002,"shaft");
                if(RingMotion.offset(t)==0){
                    var at=f.inPlayer(b.strike(RingMotion.beatIndex(t)==1));
                    check(Math.abs(at.x)<4 && -at.z>26 && -at.z<35,"contact alignment");
                    System.out.printf("t=%.0f armor=%.1f face %.2f %.2f %.2f%n",t,armor,at.x/16,1.5-at.y/16,-at.z/16);
                }
            }
        }
    }
}
