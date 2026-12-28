package com.lesha_top1972.basedefense.client.weapon;

import org.joml.Vector3f;
import static com.lesha_top1972.basedefense.weapon.BloodBladesSequence.*;
import static com.lesha_top1972.basedefense.client.weapon.BloodBladesMotion.*;

/** Run without bootstrapping Minecraft. Check the actual sampled poses rather than keyframes alone. */
public final class BloodBladesCheck {
    private static void check(boolean pass,String msg){if(!pass)throw new AssertionError(msg);}
    public static void main(String[] args){
        check(DAMAGE==4,"base damage per cut");
        var history=new History();
        history.push(new Root(0,64,0,179,-30));
        history.push(new Root(1,64,0,-179,32));
        var mid=history.sample(.5f);
        check(mid.pitch()==1 && mid.x()==.5 && Math.abs(mid.yaw())==180,"yaw wrap");
        var zero=new Root(0,64,0,0);
        check(mid.inFrame(zero,0).distance(new Vector3f(8,0,0))<.001,"world trail");
        check(mid.inFrame(zero,90).distance(new Vector3f(0,0,8))<.001,"turn trail");
        history.push(new Root(100,64,100,0));
        check(history.sample(3).x()==100,"no trail across teleport");
        check(plant(0,4,1,1,true)<.6f && plant(0,4,1,0,true)==1,"walking versus planted");
        check(plant(6,10,1,1,true)==1 && plant(6,10,1,0,false)==0,"jump versus ground");
        check(!valid(-1) && count()==7 && !valid(count()),"bad clips");
        for(int i=0;i<count();i++){
            var b=beat(i);
            check(b.next()-b.hit()+beat(next(i,b.next())).hit()>=10,"vanilla hurt window "+i);
            check(b.halfArc()%3==0 && (b.right() || b.left()),"fan and leading hand");
            double distance=0;
            for(int until=4;until>=1;until--){
                check(b.step(until)>0 && b.step(until)<=1.5,"sweep distance");
                distance+=b.step(until);
            }
            check(distance<2 && b.step(0)==0 && b.step(5)==0,"dash limits");
            check(feet(i,b.hit(),1,1,0,true,false).angle()<0 == (i==2 || i==5),"lead foot");
            check(feet(i,b.next(),1,1,0,true,false).angle()>0,"stance at handoff");
            check(next(i,WINDOW)==(i+1)%count() && next(i,WINDOW+1)==0,"reset");
            check(!canBuffer(i,b.next()-BUFFER-1) && canBuffer(i,b.next()-1) && !canBuffer(i,b.next()),"buffer");
            check(b.hit()<b.next() && b.next()<b.length() && b.length()<=WINDOW,"contact order");
            check(clock(i,b.hit())==b.hit() && clock(i,b.next())==b.next(),"clock shift");
            check(lift(i,b.hit())==0 && turn(i,b.next())%360==0,"root reset");
            check(framing(i,0)==0 && framing(i,b.next())==0 && framing(i,b.hit())>0,"camera handoff");
            for(int fps:new int[]{20,30,60,144}){
                float last=-1;
                for(int frame=0;frame<=fps*b.length()/20;frame++){
                    float t=clock(i,frame*20f/fps);
                    float arc=framing(i,frame*20f/fps);
                    check(arc>=0 && arc<=1,"camera range");
                    check(t>last,"non-monotone playback");
                    last=t;
                }
            }
            int prev=(i+count()-1)%count();
            // Every legal late follow-up must start at the previous clip's sampled pose.
            for(int age=beat(prev).next();age<beat(prev).length();age++){
                float[] prior=keys(prev,age,null);
                float[] first=keys(i,0,prior);
                for(int k=1;k<prior.length;k++)check(Math.abs(prior[k]-first[k])<.001,"late handoff");
            }
            for(int mode=0;mode<6;mode++){
                float[] entry=mode==0?null:keys(prev,beat(prev).next(),null);
                float armor=mode%2==1?.52f:0;
                float aim=mode<2?0:mode<4?-30:32;
                boolean crouched=mode==3 || mode==5;
                Vector3f[] priorTip=new Vector3f[2];
                float previous=-1;
                float travel=0;
                for(int j=0;j<=b.length()*50;j++){
                    float t=clock(i,j*.02f);
                    String id=i+" mode="+mode+" t="+t;
                    check(t>previous,"time "+id);
                    previous=t;
                    float[] v=keys(i,t,entry);
                    if(j==0 && entry!=null)for(int k=1;k<v.length;k++)check(Math.abs(v[k]-entry[k])<.001,"handoff");
                    float w=entry!=null && t<1.65f?1:weight(i,t);
                    locomotion(v,mode==0?0:1,t*.6f,mode==1?1:0,aim,w);
                    if(crouched)v[2]+=10;
                    float speed=mode==0?0:1;
                    float hip=(crouched?15:12)+feet(i,t,v[4],plant(i,t,w,speed,true),speed,true,crouched).drop();
                    var r=solve(v,hip,0,armor);
                    check(r.main().hand().distance(r.off().hand())>3.7f,"palms "+id);
                    for(int n=0;n<2;n++){
                        var blade=n==0?r.main():r.off();
                        float d=blade.hand().distance(n==0?r.right():r.left());
                        check(d>=3.3f && d<=9.06f,"arm "+id);
                        check(Math.abs(blade.normal().length()-1)<.001 && Math.abs(blade.edge().dot(blade.axis()))<.001,"basis "+id);
                        var tip=blade.tip();
                        check(Math.abs(blade.hand().distance(tip)-23)<.001,"rigid blade "+id);
                        check(tip.isFinite() && tip.y<24.1f,"floor "+id);
                        for(float u=0;u<=1;u+=.04f){
                            Vector3f q=blade.point(u,0,0).sub(r.neck());
                            check(q.y>0 || q.y< -9 || Math.abs(q.x)>5 || Math.abs(q.z)>5,"helmet "+id);
                            r.chest().transformTranspose(q);
                            check(q.y<0 || q.y>12 || Math.abs(q.x)>5 || Math.abs(q.z)>3.35,"torso "+id);
                        }
                        tip.rotateY(turn(i,t)*KatanaMotion.DEG).add(0,-16*lift(i,t),0);
                        if(j==50*b.hit() && mode<=1 && (finisher(i) || n==(b.right()?0:1))){
                            check(Math.abs(tip.x)<3.1f && tip.z< -30 && tip.y<11,"contact line "+id);
                        }
                        if(priorTip[n]!=null){
                            float step=tip.distance(priorTip[n]);
                            check(step<3.5f,"jump "+id);
                            travel+=step;
                        }
                        priorTip[n]=tip;
                    }
                }
                check(travel>80,"coverage "+i);
            }
        }
        System.out.println("Blood blades motion and timing checks passed");
    }
}
