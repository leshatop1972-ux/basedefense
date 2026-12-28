package com.lesha_top1972.basedefense.client.weapon;

import java.util.HashSet;
import org.joml.Vector3f;
import static com.lesha_top1972.basedefense.client.weapon.HammerTracks.*;
import static com.lesha_top1972.basedefense.client.weapon.HammerMotion.*;
import static com.lesha_top1972.basedefense.weapon.HammerSequence.*;

/** Pure JVM checks. Exercises the same clock and rigid grip used in play. */
public final class HammerCheck {
    private static void check(boolean ok,String why){
        if(!ok)throw new AssertionError(why);
    }
    private static void near(float actual,float expected,float tolerance,String why){
        check(Math.abs(actual-expected)<tolerance,why+" "+actual+" vs "+expected);
    }

    private static void combo(){
        check(!valid(-1) && !valid(4),"packet stage bounds");
        var clock=new Clock();
        int now=118;
        check(clock.press(now) && clock.stage()==0,"first press");
        int lastHit=-100,sum=0;
        int[] damage={6,7,8,12};
        for(int stage=0;stage<4;stage++){
            var b=clock.current();
            check(clock.stage()==stage && b.damage==damage[stage],"stage damage");
            check(!clock.press(now+b.next-b.buffer-1),"early input");
            check(!clock.advance(now+b.next-1),"early queue");
            check(b.whoosh()>0 && b.whoosh()<b.hit && b.hit<b.next && b.next<b.length,"cue order");
            check(b.landing()==(stage==3?17:-1),"separate floor contact");
            check(b.halfArc%3==0,"symmetric arc ends");
            check(now+b.hit-lastHit>10,"respect hurt resistance");
            var rays=new HashSet<Integer>();
            for(int i=0;i<=2*b.halfArc/3;i++){
                int a=((i+1)/2)*3*(i%2==0?1:-1);
                check(Math.abs(a)<=b.halfArc && rays.add(a),"ray order");
            }
            check(rays.contains(-b.halfArc) && rays.contains(0) && rays.contains(b.halfArc),"coverage");
            for(int i=0;i<12;i++)check(!clock.press(now+b.next-b.buffer),"buffer started early");
            check(!clock.advance(now+b.next-1),"buffer fired early");
            sum+=b.damage;lastHit=now+b.hit;now+=b.next;
            check(clock.advance(now) && !clock.advance(now),"one press, one advance");
        }
        check(sum==33 && clock.stage()==0,"cycle");
        check(clock.press(now+WINDOW) && clock.stage()==1,"last legal tick");
        check(clock.expired(now+2*WINDOW+1),"drop chain");
        check(clock.press(now+2*WINDOW+1) && clock.stage()==0,"reset");
        var early=new Clock();
        early.press(7);
        early.press(8);
        check(!early.advance(70),"no auto repeat");
    }

    private static void poses(){
        check(HammerMesh.distantFacets()>0 && HammerMesh.distantFacets()*4<HammerMesh.facets(),
                "distance mesh budget");
        for(int stage=0;stage<4;stage++){
            var b=beat(stage);
            for(float aim:new float[]{-33,0,36}){
                for(float armor:new float[]{0,.6f}){
                    var input=new Input(stage,null,0,aim,0,0,0,0,armor,true,false,12,0,b.hit,1);
                    float last=-1;
                    for(int i=0;i<=b.length*8;i++){
                        float age=i/8f;
                        float t=time(stage,age,b.hit);
                        check(t>=last && t-last<=1,"clock reversal");
                        last=t;
                        var f=input.frame(age);
                        var r=f.body();
                        check(r.rotation().isFinite() && r.butt().isFinite(),"nonfinite mesh");
                        near(r.lead().distance(r.rear()),f.keys()[SPAN],.002f,"grip spacing");
                        near(r.butt().distance(r.rear()),f.keys()[REAR],.002f,"butt offset");
                        near(r.rotation().transform(new Vector3f(1,0,0)).distance(r.face()),0,.001f,"plate basis");
                        near(r.rotation().transform(new Vector3f(0,1,0)).distance(r.shaft()),0,.001f,"haft basis");
                        check(r.right().distance(r.lead())<8.6f && r.left().distance(r.rear())<8.6f,"arm length");
                        check(r.lowest()-16*f.lift()<24.06f,"floor");
                        check(Math.abs(f.headYaw()/KatanaMotion.DEG-f.keys()[TWIST])<78.1f,"neck twist");
                        if(stage==3 && age>=9 && age<=13.5f){
                            var helmet=new Vector3f(0,-4,0).rotateX(f.headPitch(aim*KatanaMotion.DEG))
                                    .rotateY(f.headYaw()).add(r.neck());
                            float axis=new Vector3f(helmet).sub(r.butt()).dot(r.shaft());
                            check(helmet.distance(r.point(0,axis,0))>6f,"shaft at head");
                        }
                        var feet=HammerFootwork.solve(f,stage,t);
                        check(feet.front().x()>0 && feet.back().x()<0 && feet.front().z()<feet.back().z(),"crossed feet");
                    }
                    var end=input.frame(b.length).body();
                    var rest=new Input(-1,null,0,aim,0,0,0,0,armor,true,false,12,0,-1,1).frame(0).body();
                    near(end.head().distance(rest.head()),0,.003f,"rest");
                    if(aim==0){
                        var f=input.frame(b.hit);
                        var edge=f.inPlayer(f.body().strike(b.backswing()));
                        check(Math.abs(edge.x)<6 && edge.z< -23,"contact misses aim "+stage+" "+edge);
                    }
                }
            }
            int next=(stage+1)%4;
            for(int tick=b.next;tick<b.length;tick++){
                var release=keys(stage,tick,null);
                var nextPose=keys(next,0,handoff(release));
                for(int j=1;j<release.length;j++){
                    float diff=release[j]-nextPose[j];
                    near(j==PIVOT?(float)Math.IEEEremainder(diff,360):diff,0,.001f,"handoff");
                }
            }
            near(time(stage,b.hit,b.hit),b.hit,.0001f,"contact time");
            near(time(stage,b.next,b.hit),b.next,.0001f,"recovery");
            check(time(stage,b.hit+.6f,b.hit)<time(stage,b.hit+.6f,-1),"contact catch");
        }
    }
    private static void camera(){
        for(float yaw:new float[]{-181,0,93,361})for(float pitch:new float[]{-90,-40,0,70,90})
            for(float side:new float[]{-1,0,1}){
                var normal=SpearView.offset(yaw,pitch,side,0);
                var wider=SpearView.offset(yaw,pitch,side,0,1);
                var direction=SpearView.direction(pitch,yaw);
                check(wider.dotProduct(direction)<normal.dotProduct(direction),"camera space");
                if(pitch==0)near((float)(wider.y-normal.y),.24f,.001f,"headroom");
            }
    }
    private static void path(){
        var h=new HammerPath();
        h.push(new HammerPath.Root(0,1,0,179,-25));
        h.push(new HammerPath.Root(0,1,1,-179,35));
        var half=h.sample(.5f);
        near(half.pitch(),5,.001f,"pitch history");
        near(Math.abs(half.yaw()),180,.001f,"shortest turn");
        near(half.inFrame(h.sample(0),91).length(),8,.001f,"stride history");
        h.push(new HammerPath.Root(17,1,8,0,0));
        near(h.available(0),0,.001f,"teleport cut");
    }

    public static void main(String[] args){
        combo();poses();camera();path();
        System.out.println("Hammer timing, geometry, stance and camera checks passed");
    }
}
