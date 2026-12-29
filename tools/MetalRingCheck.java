package com.lesha_top1972.basedefense.client.weapon;

import static com.lesha_top1972.basedefense.skill.SkillTimeline.RING;

public final class MetalRingCheck {
    private static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    public static void main(String[] args){
        var cursor=RING.start();
        int count=0;
        for(int t=0;t<=RING.duration();t++){
            int i=cursor.poll(t);
            if(i>=0)check(i==count++ && t==RING.hit(i),"contact");
            check(cursor.poll(t)==-1,"duplicate");
        }
        check(count==3,"three contacts");
        for(float armor:new float[]{0,.6f}){
            var input=new HammerMotion.Input(RingMotion.TRACK,null,0,0,0,0,0,0,armor,true,false,12,0,-1,1);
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
