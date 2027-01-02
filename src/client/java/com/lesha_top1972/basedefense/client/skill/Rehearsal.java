package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.client.weapon.CleaverMotion;
import com.lesha_top1972.basedefense.skill.Skill;
import com.lesha_top1972.basedefense.skill.CrimsonScore;
import com.lesha_top1972.basedefense.skill.TestSequence;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import net.minecraft.util.math.Vec3d;
import java.util.*;
import static com.lesha_top1972.basedefense.client.skill.Score.Lane.*;

/** Deterministic 3-D blocking pass. Model coordinates are pixels, stage coordinates are blocks. */
final class Rehearsal {
    record Face(Vector3f[] points,int color,float depth) {}
    final List<Face> faces=new ArrayList<>();
    final EnumMap<Score.Lane,Vector3f> handles=new EnumMap<>(Score.Lane.class);
    private final Score score;
    private final boolean armored;
    private final int width,height;
    private float yaw,pitch,zoom,turn,compression;
    private Vector3f pivot,root;
    private int ghost;
    private boolean moving;
    boolean framed=true;

    static Vector3f foe(float t,boolean moving) {
        return moving?v(.68f*(float)Math.sin(t*.067),0,1.65f*(float)Math.sin(t*.078)):v(0,0,0);
    }
    private boolean visible(Vector3f center) {
        for(int x:new int[]{-1,1})for(int z:new int[]{-1,1})for(int y:new int[]{0,2}){
            var p=project(new Vector3f(center).add(.36f*x,y,.36f*z));
            if(p.z<.1f || p.x<2 || p.x>width-2 || p.y<2 || p.y>height-2)return false;
        }
        return true;
    }
    private static net.minecraft.util.math.Vec3d retreat(net.minecraft.util.math.Vec3d pos,int back,float t,boolean moving) {
        if(t<=back)return pos;
        var q=foe(back,moving);
        var away=pos.subtract(q.x,0,q.z);
        double step=TestSequence.retreat(back,away.length(),.3);
        return step<=.15?pos:pos.add(away.normalize().multiply(step*smooth((t-back)/TestSequence.retreatTicks(back))));
    }
    private static Vector3f route(Score s,float t,boolean moving) {
        return route(s,t,moving,2.3);
    }
    static Vector3f route(Score s,float t,boolean moving,double distance) {
        if(s.skill==Skill.BLOOD_SQUALL)return v(0,0,-8-s.at(RUN,t));
        if(s.skill==Skill.BLOOD_FEAST){
            double gap=2.7;
            for(int i=0;i<CrimsonScore.FEAST.count();i++){
                for(int left=8;left>0;left--){
                    int tick=CrimsonScore.FEAST.hit(i)-left;
                    if(tick<CrimsonScore.start(i))continue;
                    double fraction=Math.max(0,Math.min(1,t-tick+1));
                    gap-=CrimsonScore.advance(i,left,gap)*fraction;
                }
            }
            return v(0,0,-(float)gap-.3f-s.at(RUN,t));
        }
        if(s.skill.hands!=null){
            var combo=s.skill.hands;
            float gap=2.6f,side=0;
            for(int i=0;i<combo.clock.count();i++){
                for(int left=combo.provoke(i)?18:7;left>0;left--){
                    float k=Math.max(0,Math.min(1,t-combo.clock.hit(i)+left+1));
                    double step=combo.stride(i,left,gap-.3)*k;
                    gap-=step;
                    side+=(combo.right(i)?-1:1)*Math.min(.15,Math.abs(step)*.27);
                }
            }
            return v(side,0,-gap-s.at(RUN,t));
        }
        if(s.skill!=Skill.STRENGTH_TEST) {
            Vector3f p=v(0,0,-2.3f);
            if(s.skill==Skill.BLOCK_TREMOR) {
                p.z-=1.35f*smooth((t-8)/4);
                p.z+=2.5f*smooth((t-13)/4);
            }
            return p.normalize(Math.max(.75f,p.length()+s.at(RUN,t)));
        }
        var axis=new net.minecraft.util.math.Vec3d(0,0,1);
        var pos=axis.multiply(-distance);
        for(int i=0;i<TestSequence.COUNT;i++){
            if(i==0||i>=3) {
                int back=i==0?TestSequence.BACK_A:i==3?TestSequence.BACK_B:TestSequence.BACK_C;
                pos=retreat(pos,back,t,moving);
                if(i==4)pos=retreat(pos,TestSequence.REBRACE,t,moving);
            }
            int start=TestSequence.launch(i),duration=TestSequence.hit(i)-start;
            double budget=7.6;
            for(int k=0;k<duration && t>start+k;k++){
                var q=foe(start+k,moving);
                var step=TestSequence.pursue(pos,new net.minecraft.util.math.Vec3d(q.x,0,q.z),axis,i,1.72,k,duration,budget);
                pos=pos.add(step.multiply(Math.min(1,t-start-k)));
                budget-=step.length();
            }
        }
        Vector3f p=v((float)pos.x,0,(float)pos.z);
        Vector3f offset=new Vector3f(p).sub(foe(t,moving));
        return offset.lengthSquared()<1e-6f?p:p.fma(s.at(RUN,t),offset.normalize());
    }
    private List<Vector3f[]> capture;

    static List<Vector3f[]> silhouette(Score s,float t) {
        return new Rehearsal(s,t).capture;
    }
    private Rehearsal(Score s,float t) {
        score=s;armored=false;width=height=1;
        capture=new ArrayList<>();
        actor(t);
    }
    private static final float RAD=(float)Math.PI/180;
    private static final int[][] SIDES={{0,1,3,2},{4,6,7,5},{0,4,5,1},{2,3,7,6},{0,2,6,4},{1,5,7,3}};
    private static Vector3f v(float x,float y,float z){return new Vector3f(x,y,z);}
    private static float smooth(float t){t=Math.min(1,Math.max(0,t));return t*t*(3-2*t);}
    private static Vector3f mix(Vector3f a,Vector3f b,float t){return new Vector3f(a).lerp(b,t);}

    static Vector3f path(Score s,float t) {
        return route(s,t,false);
    }

    Rehearsal(Score s,float t,int width,int height,float orbit,float tilt,float distance,
              boolean auto,boolean armor,boolean ghosts,boolean fx) {
        this(s,t,width,height,orbit,tilt,distance,auto,armor,ghosts,fx,false);
    }
    Rehearsal(Score s,float t,int width,int height,float orbit,float tilt,float distance,
              boolean auto,boolean armor,boolean ghosts,boolean fx,boolean track) {
        moving=track && s.skill==Skill.STRENGTH_TEST;
        this.width=width;this.height=height;score=s;armored=armor;
        root=route(s,t,moving);
        pivot=new Vector3f(root).mul(.72f).add(0,1.27f,0);
        if(auto && (s.skill.crimson() || s.skill==Skill.STRENGTH_TEST || s.skill.hands!=null)) {
            compression=SkillView.compression(s,t)*MotionStudio.cameraStrength();
            float prior=Math.max(0,t-2);
            var past=route(s,prior,moving).lerp(foe(prior,moving),.5f);
            var a=new Vec3d(root.x,root.y,root.z);
            var f=foe(t,moving);
            var b=new Vec3d(f.x,f.y,f.z);
            var lag=TigerCamera.lag(a,b,new Vec3d(past.x,past.y,past.z));
            var shot=s.skill.crimson()?CrimsonBow.frame(s.skill==Skill.BLOOD_SQUALL,t,0,-1,0,a,b,MotionStudio.cameraStrength())
                    :s.skill.hands!=null?TigerCamera.hands(s.skill.hands,t,0,-1,0,a,b,lag,1.9,.6,.625,width/(double)height,MotionStudio.cameraStrength())
                    :TigerCamera.compose(s,t,0,-1,0,a,b,lag,1.9,.6,.625,width/(double)height,MotionStudio.cameraStrength());
            orbit=shot.yaw();tilt=shot.pitch();distance=shot.distance();
            pivot.set((float)shot.pivot().x,(float)shot.pivot().y,(float)shot.pivot().z);
        } else if(auto) {
            var shot=SkillView.direct(s,t,0,10,1.62f);
            orbit=shot.yaw();tilt=shot.pitch();distance=shot.distance();
            pivot.set(root).add(0,shot.height(),0);
        }
        yaw=orbit*RAD;pitch=tilt*RAD;zoom=distance;
        for(int j=-7;j<=7;j++) {
            float r=.009f;
            quad(v(j,0,-9),v(j+r,0,-9),v(j+r,0,3),v(j,0,3),0x554b6076);
            quad(v(-8,0,j-3),v(8,0,j-3),v(8,0,j-3+r),v(-8,0,j-3+r),0x554b6076);
        }
        framed=visible(root)&&visible(foe(t,moving));
        root=foe(t,moving);turn=0;
        boolean hit=false;
        for(int h:s.hits) if(t>=h && t<h+2) hit=true;
        int target=hit?0xfffac773:0xff804345;
        box(v(0,9,0),new Matrix3f(),8,12,5,target);
        box(v(0,0,0),new Matrix3f(),8,8,8,target);
        for(int side:new int[]{-1,1}) {
            box(v(2*side,18,0),new Matrix3f(),3.9f,12,4,0xff473948);
            box(v(6*side,9,0),new Matrix3f(),4,12,4,target);
        }
        if(ghosts) for(int side:new int[]{-1,1}) {
            ghost=side;actor(Math.max(0,Math.min(s.length,t+side*2.5f)));
        }
        if(fx && s.skill==Skill.STRENGTH_TEST) {
            for(int j=1;j<=2;j++) if(t>=j*1.5f && TigerSweep.running(t-j*1.5f)){
                ghost=-2;actor(t-j*1.5f);
            }
        }
        ghost=0;actor(t);
        if(fx && s.skill==Skill.STRENGTH_TEST) TigerSweep.draw(t,s,(a,b,c,d,e,f,g,h)->{
            float[] color=new float[4];
            for(int j=0;j<4;j++) color[j]=(e[j]+f[j]+g[j]+h[j])*.25f;
            quad(world(a),world(b),world(c),world(d),rgb(color[0],color[1],color[2],color[3]));
        });
        faces.sort(Comparator.comparingDouble(Face::depth).reversed());
    }

    private Vector3f world(Vector3f p){return new Vector3f(p).rotateY(turn).add(root);}
    private Vector3f model(Vector3f p){return world(v(p.x,24-p.y,-p.z).div(16));}
    private Vector3f project(Vector3f p) {
        var a=new Vector3f(p).sub(pivot).rotateY(yaw).rotateX(-pitch);
        float z=zoom+a.z;
        float k=height*.8f/Math.max(.08f,z);
        return v(width*.5f-a.x*k*(1+compression),height*.5f-a.y*k*(1-.53f*compression),z);
    }
    private static int rgb(float r,float g,float b,float a) {
        return (int)(a*255)<<24|(int)(r*255)<<16|(int)(g*255)<<8|(int)(b*255);
    }
    private void quad(Vector3f a,Vector3f b,Vector3f c,Vector3f d,int color) {
        if(capture!=null){capture.add(new Vector3f[]{a,b,c,d});return;}
        Vector3f[] q={project(a),project(b),project(c),project(d)};
        float z=0;
        for(Vector3f p:q) {
            if(!p.isFinite()) throw new IllegalStateException("Non-finite stage vertex");
            if(p.z<.09f)return;
            z+=p.z;
        }
        faces.add(new Face(q,color,z*.25f));
    }
    private void box(Vector3f p,Matrix3f r,float w,float h,float depth,int col) {
        Vector3f[] pts=new Vector3f[8];
        for(int i=0;i<8;i++) pts[i]=model(r.transform(v((i&1)==0?-w:w,(i&2)==0?-h:h,(i&4)==0?-depth:depth).mul(.5f)).add(p));
        for(int i=0;i<6;i++) {
            int[] k=SIDES[i];
            float light=switch(i){case 2->1;case 3->.46f;case 0,1->.87f;default->.68f;};
            int shade=ghost!=0?(ghost==-2?0x21f22232:ghost<0?0x2143b4f2:0x21ffad50):rgb((col>>16&255)*light/255,(col>>8&255)*light/255,(col&255)*light/255,1);
            quad(pts[k[0]],pts[k[1]],pts[k[2]],pts[k[3]],shade);
        }
    }
    private void bone(Vector3f a,Vector3f b,float size,int color) {
        Vector3f axis=new Vector3f(b).sub(a);
        float len=axis.length();
        if(len<.001f)return;
        var rot=new org.joml.Quaternionf().rotationTo(v(0,1,0),axis.normalize());
        box(mix(a,b,.5f),new Matrix3f().set(rot),size,len+.42f,size,color);
    }
    private void mark(Score.Lane lane,Vector3f p) {
        if(capture==null&&ghost==0) handles.put(lane,project(model(p)));
    }
    private void actor(float t) {
        if(capture!=null){root=v(0,0,0);turn=0;}
        else {
            root=route(score,t,moving);
            var direction=foe(t,moving).sub(root);
            turn=(float)Math.atan2(direction.x,direction.z);
        }
        var st=new SkillRig.St();
        Matrix3f chest;
        Vector3f neck,hip;
        float front,back,lift,lead=0,head=score.at(HEAD,t)*RAD;
        int plate=armored?0xff47bfc6:0xff5875a3,skin=0xffdf986b;
        if(score.skill==Skill.BLOOD_FEAST){
            var rig=com.lesha_top1972.basedefense.client.weapon.BloodBladesMotion.blocking(t,armored);
            root.y+=rig.lift();turn+=rig.turn()*RAD;
            hip=rig.hip();neck=rig.neck();chest=rig.chest();
            front=-rig.reach();back=rig.reach();lift=rig.heel();
            SkillRig.WeaponArms.solve(null,st.r,chest,rig.right(),rig.main(),-1,0,0);
            SkillRig.WeaponArms.solve(null,st.l,chest,rig.left(),rig.off(),1,0,0);
            bone(rig.main(),rig.endR(),1.95f,0xffff3044);
            bone(rig.off(),rig.endL(),1.95f,0xffc71634);
        }else if(score.skill.hands!=null || score.skill==Skill.BLOOD_SQUALL){
            float w=smooth(t/3)*smooth((score.length-t)/6);
            float[] p=score.skill==Skill.BLOOD_SQUALL?CrimsonBow.pose(t):HandMotion.sample(score.skill.hands,t);
            hip=v(0,12+w*(p[4]+4*score.at(STANCE,t))*(armored?.62f:1),p[5]*w);
            chest=new Matrix3f().rotateZ((p[3]*w+score.at(BANK,t))*RAD)
                    .rotateY((p[2]*w+score.at(TURN,t))*RAD).rotateX((p[1]*w+score.at(LEAN,t))*RAD);
            neck=chest.transform(v(0,-12,0)).add(hip);
            head+=p[1]*RAD*w*.24f;
            HandMotion.fists(st,chest,neck,p,w,score,t);
            if(score.skill==Skill.BLOOD_SQUALL){
                CrimsonBow.geometry(st,t,(a,b,size,col)->bone(a,b,2*size,0xff000000|col));
                for(int i=0;i<CrimsonScore.COUNT && t<CrimsonScore.RELEASE;i++){
                    float k=smooth((t-CrimsonScore.form(i))/5);
                    if(k==0)continue;
                    var c=CrimsonScore.crown(Vec3d.ZERO,i);
                    var center=v((float)c.x*16,24-(float)c.y*16,-(float)c.z*16);
                    float f=.16f+.84f*smooth((t-27)/13);
                    var axis=v(0,1-f,-f).normalize();
                    bone(new Vector3f(center).fma(-23*k,axis),new Vector3f(center).fma(17*k,axis),1.7f,0xffec143b);
                }
            }
            front=p[6]*w;back=p[7]*w;lead=p[8]*w;lift=p[9]*w;
            mark(X,st.r.t);mark(OFFX,st.l.t);
        } else if(score.skill==Skill.STRENGTH_TEST) {
            var sample=CleaverMotion.sampleTest(score,t,armored);
            var rig=sample.rig();
            chest=rig.chest();neck=rig.neck();hip=v(0,12+sample.drop(),0);
            front=-sample.reach()*.66f;back=sample.reach();lift=sample.heel();head+=sample.pitch();
            SkillRig.WeaponArms.solve(null,st.r,chest,rig.right(),rig.grip(),-1,sample.roll(),score.at(ELBOW,t));
            SkillRig.WeaponArms.solve(null,st.l,chest,rig.left(),rig.support(),1,-sample.roll()*.6f,score.at(LEFT,t));
            Matrix3f q=new Matrix3f().set(rig.orientation());
            Vector3f g=rig.grip();
            box(g,q,1.6f,13,1.6f,0xff44242d);
            box(q.transform(v(0,5,0)).add(g),q,6,5,4,0xffae783b);
            box(q.transform(v(0,14,0)).add(g),q,5,17,1.7f,0xff76323b);
            box(q.transform(v(2.4f,15,0)).add(g),q,1,17,1.8f,0xffffb343);
            mark(YAW,q.transform(v(0,23,0)).add(g));
            mark(X,g);
        } else {
            float ct=score.skill==Skill.BLOCK?-1:t;
            float w=ct<0?smooth(t/10):1;
            float[] p=SkillRig.pose(SkillRigKeys.TP,score.skill.ordinal(),w,ct,0,26);
            float drop=12*(1-(float)Math.cos((Math.abs(p[20])+Math.abs(p[21]))*.5f))+p[24]+4*score.at(STANCE,t);
            hip=v(0,12+drop*(armored?.62f:1),Motion.TRANSFER.at(ct)*w);
            chest=new Matrix3f().rotateZ(Motion.BANK.at(ct)*w+score.at(BANK,t)*RAD)
                    .rotateY(p[19]+score.at(TURN,t)*RAD).rotateX(p[18]+score.at(LEAN,t)*RAD);
            neck=chest.transform(v(0,-12,0)).add(hip);
            SkillRig.guardArms(st,chest,neck,p,w,ct,0,score,t);
            mark(X,st.r.t);mark(OFFX,st.l.t);
            float k=ct<0?.55f:1;
            front=(-3.2f*k+Motion.LEAD.at(ct))*w;back=(2.6f*k+Motion.REAR.at(ct))*w;lift=Motion.REAR_UP.at(ct)*w;
        }
        box(mix(hip,neck,.5f),chest,armored?9:8,12,armored?5:4,plate);
        var skull=new Matrix3f().rotateX(head);
        var center=skull.transform(v(0,-4,0)).add(neck);
        box(center,skull,8,8,8,skin);
        box(skull.transform(v(0,-6,0)).add(neck),skull,armored?9:8.1f,4,armored?9:8.1f,armored?plate:0xff392832);
        box(skull.transform(v(0,-3, -4.1f)).add(neck),skull,6,1,.3f,0xff372739);
        mark(HEAD,center);mark(LEAN,neck);mark(STANCE,hip);mark(ELBOW,st.r.e);mark(LEFT,st.l.e);
        for(var arm:List.of(st.r,st.l)){
            bone(arm.s,arm.e,armored?4.7f:4,plate);
            bone(arm.e,arm.t,3.96f,skin);
        }
        for(int side:new int[]{-1,1}) {
            var a=new Vector3f(hip).add(side*1.9f,0,0);
            var b=v(side*2.95f,22-(side<0?lift+score.at(HEEL,t):score.skill.hands!=null?lead:Motion.LEAD_UP.at(score.skill==Skill.BLOCK_TREMOR?t:-1)),
                    side<0?back:front-score.at(STEP,t));
            var axis=new Vector3f(b).sub(a);
            float bend=(float)Math.sqrt(Math.max(0,25-axis.lengthSquared()*.25f));
            var pole=v(.18f*side,0,-1);
            axis.normalize();
            var knee=mix(a,b,.5f).add(pole.fma(-pole.dot(axis),axis).normalize(bend));
            bone(a,knee,4,0xff49587b);bone(knee,b,4,armored?plate:0xff3b4965);
            box(b,new Matrix3f(),4,4,4.4f,0xff504457);
            mark(side<0?HEEL:STEP,b);
        }
    }
}
