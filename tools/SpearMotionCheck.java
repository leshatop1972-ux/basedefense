package com.lesha_top1972.basedefense.client.weapon;

import org.joml.Vector3f;
import static com.lesha_top1972.basedefense.weapon.SpearSequence.*;

public final class SpearMotionCheck {
    private static void checkCamera(){
        var eye=new net.minecraft.util.math.Vec3d(123,64,-52);
        for(float yaw:new float[]{-359,-180,-91,0,89,179,719})
        for(float pitch:new float[]{-90,-89,-65,-30,0,30,65,89,90})
        for(float side:new float[]{-1,0,1})for(float zoom:new float[]{0,1}){
            var forward=SpearView.direction(pitch,yaw);
            var offset=SpearView.offset(yaw,pitch,side,zoom);
            check(offset.dotProduct(forward)<-2.5,"rear view");
            if(pitch==0){
                check(offset.y>.3,"camera height");
                var right=SpearView.direction(0,yaw+90);
                check(Math.abs(offset.dotProduct(right)-side*(1.48-.32*zoom))<.002,"camera shoulder");
            }
            for(double scale:new double[]{0,.15,.55,1}){
                var view=SpearView.compose(eye,forward,offset.multiply(scale),yaw);
                var dir=SpearView.direction(view.pitch(),view.yaw());
                var aim=eye.add(forward.multiply(SpearView.FOCUS)).subtract(view.position()).normalize();
                check(dir.dotProduct(aim)>.9999,"camera convergence");
            }
        }
        var stride=eye.add(.6,.2,0);
        var follow=SpearView.follow(eye,stride,.016);
        check(follow.y==stride.y && follow.x<stride.x && stride.x-follow.x<=.18001,"bounded stride damping");
        check(SpearView.follow(eye,eye.add(4,0,0),.016).x==eye.x+4,"no teleport drag");
        check(SpearView.follow(eye,stride,.2)==stride,"reset after frame stall");
        check(SpearView.slide(1,0,.016)>.8f && SpearView.slide(0,1,.016)<.1f,"smooth shoulder");
        check(SpearView.recover(4,.35,.03)==.35,"wall collision");
        check(Math.abs(SpearView.recover(.35,4,.05)-.7)<1e-6,"wall recovery");
        check(SpearView.tint(3)!=SpearView.tint(2.999) && SpearView.tint(3)==SpearView.tint(4.5)
                && SpearView.tint(4.501)==SpearView.tint(Double.POSITIVE_INFINITY),"reticle range");
    }
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        checkCamera();
        for(double d:new double[]{0,2.9999,3,3.6,4.5,4.5001,Double.POSITIVE_INFINITY}){
            check((SpearView.tint(d)==0xffffcc50)==(damage(d)==9),"yellow cross matches damage");
        }
        check(damage(2.999)==5 && damage(3)==9 && damage(4.5)==9 && damage(4.501)==0,"tip range");
        check(next(0,10)==1 && next(1,11)==2 && next(2,22)==3 && next(3,12)==4 && next(4,19)==0 && next(1,23)==0,"chain");
        check(!validClip(-1) && !validClip(10),"reject invalid animation");
        int[] order={0,1,2,6,7,3,4,5,8,9};
        for(int n=0;n<order.length;n++){
            int i=order[n],stage=n%5;
            check(index(i)==stage && validClip(i),"clip index");
            check(next(stage,beat(i).next())==(stage+1)%5 && next(stage,WINDOW+1)==0,"buffer and timeout");
            check(clip(stage,n>=5)==i && beat(i).hit()==beat(clip(stage,false)).hit(),"shared combat clock");
            check(beat(i).halfArc()==new int[]{0,90,0,36,90,0,66,0,66,0}[i],"attack geometry");
            int previous=order[(n+9)%10];
            var prior=SpearMotion.pose(previous,beat(previous).next(),null,0,0,0,0);
            var incoming=SpearMotion.pose(i,0,prior,0,0,0,0,1);
            for(int k=1;k<prior.length;k++)check(Math.abs(prior[k]-incoming[k])<.0001,"handoff "+i);
            check(SpearMotion.release(i,beat(i).next())==0,"grip reset");
            var b=beat(i);
            check(b.hit()==new int[]{4,5,9,7,11}[stage] && b.next()==new int[]{7,8,16,12,19}[stage],"contact tempo");
            check(SpearMotion.lift(i,b.next())==0 && SpearMotion.turn(i,b.next())%360==0,"clean handoff");
            check(SpearMotion.lift(i,b.hit())==0,"landing");
            float before=-1;
            for(int j=0;j<=b.length()*50;j++){
                float tick=j*.02f,now=SpearMotion.clock(i,tick);
                check(now>before && now-before<=1.01,"monotone clock");
                before=now;
                var camera=SpearClient.camera(i,tick);
                check(camera.fov()==0 && camera.roll()==0,"stationary lens");
            }
            check(SpearMotion.clock(i,b.hit())==b.hit() && SpearMotion.clock(i,b.next())==b.next(),"sync");
            check(SpearMotion.clock(i,b.hit()+.5f)-b.hit()<.2f,"readable contact");
            double step=0;
            for(int t=0;t<b.length();t++){
                step+=b.forwardStep(t,1,0);
                check(b.forwardStep(t,0,0)==0 && b.forwardStep(t,-1,0)==0,"stationary or retreat");
                check(b.forwardStep(t,1,1)==0 && b.forwardStep(t,1,-1)==0,"dodge");
                check(b.step(t)<.36,"bounded substep");
            }
            check(Math.abs(step-new double[]{.6,0,1.2,0,1.1}[stage])<1e-6 && b.next()>b.hit(),"stride");
            for(float armor:new float[]{0,.55f})for(int mode=0;mode<5;mode++){
                float[] entry=mode==0?prior:null;
                SpearMotion.Rig prev=null;
                Vector3f previousEdge=null;
                double rotation=0;
                Vector3f lastPalm=null;
                for(int j=0;j<=b.length()*50;j++){
                    float t=SpearMotion.clock(i,j*.02f);
                    float[] v=SpearMotion.pose(i,t,entry,mode==0?0:1,t*.6f,mode==2?1:0,mode==3?-27:mode==4?31:0);
                    if(mode==4)v[2]+=10;
                    var r=SpearMotion.solve(v,12,0,armor);
                    String key=i+" t="+t+" mode="+mode;
                    check(r.butt().isFinite() && Math.abs(r.butt().distance(r.point(43.2f))-43.2)<.001,"length "+key);
                    check(r.rear().distance(r.right())<=9.11 && r.lead().distance(r.left())<=9.11,"reach "+key);
                    check(r.point(v[10]).distance(r.rear())<.001 && r.point(v[10]+v[9]).distance(r.lead())<.001,"grip "+key);
                    var action=SpearMotion.perform(v,12,0,armor,i,t);
                    check(action.lead().distance(action.left())<=9.11 && action.point(v[10]).distance(action.rear())<.001,"release "+key);
                    Vector3f edge=new Vector3f(action.axis()).rotateY(SpearMotion.turn(i,t)*KatanaMotion.DEG);
                    if(i==2)check(r.chest().transformTranspose(new Vector3f(action.axis())).x>0 && action.lead().distance(action.point(v[10]+v[9]))<.001,"two hand finish");
                    if(previousEdge!=null){
                        float angle=previousEdge.angle(edge);
                        check(angle<.085f,"edge discontinuity "+key);
                        rotation+=angle;
                    }
                    if(lastPalm!=null)check(lastPalm.distance(action.lead())<1.1f,"palm jump "+key);
                    lastPalm=action.lead();
                    previousEdge=edge;
                    if(mode==0 && j==50*b.hit())check(edge.z<-.98f,"contact aim "+key);
                    if(prev!=null)check(prev.axis().dot(r.axis())>.998 && prev.rear().distance(r.rear())<.6,"snap "+key);
                    for(float u=0;u<43.2;u+=.4f){
                        Vector3f q=action.point(u).sub(r.neck());
                        check(q.y>=0 || q.y< -9 || Math.abs(q.x)>5 || Math.abs(q.z)>5,"helmet "+key);
                        r.chest().transformTranspose(q);
                        check(q.y<=0 || q.y>=12 || Math.abs(q.x)>5 || Math.abs(q.z)>3.35,"armor "+key);
                    }
                    prev=r;
                }
                if(i==0){
                    var load=SpearMotion.solve(SpearMotion.pose(0,2.2f,entry,0,0,0,0),12,0,armor);
                    var contact=SpearMotion.solve(SpearMotion.pose(0,4,entry,0,0,0,0),12,0,armor);
                    var delta=contact.point(43.2f).sub(load.point(43.2f));
                    check(delta.z< -16 && Math.abs(delta.x)<4 && Math.abs(delta.y)<4,"straight drive "+delta);
                    check(rotation<3,"no cutting arc "+rotation);
                }
                else if(i==2)check(rotation>2,"single overhead arc "+rotation);
                else check(rotation>new double[]{4,6,0,4,6,6,3,1.3,4,6}[i],"swing coverage "+i+" "+rotation);
            }
        }
        var spin=SpearMotion.solve(SpearMotion.pose(-1,0,null,0,0,0,0),12,0,.55f);
        for(int angle=0;angle<=360;angle++){
            var turn=SpearMotion.flourish(spin,1,angle,21.6f);
            check(turn.point(21.6f).distance(spin.rear())<.001,"spin pivot");
            check(turn.lead().distance(turn.left())<9.11,"free hand");
        }
        int[] contacts=java.util.stream.IntStream.range(0,15).map(x->x*3+1).toArray();
        var clock=new com.lesha_top1972.basedefense.skill.SkillTimeline(48,contacts).start();
        for(int i=0;i<15;i++){
            check(clock.poll(contacts[i])==i && clock.poll(contacts[i])==-1,"single contact");

        }
        System.out.println("Spear checks passed");
    }
}
