package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.skill.TestSequence;
import net.minecraft.util.math.Vec3d;
import static com.lesha_top1972.basedefense.client.skill.Score.Lane.*;

/** Shared by the studio and the local player. The axis belongs to the scene, not the rotating arms. */
final class TigerCamera {
    private TigerCamera() {}
    record Frame(Vec3d pivot,float yaw,float pitch,float distance) {}
    private record Key(int tick,float angle,float pitch,float distance,float lift,float focus) {}
    private static final Key[] TRACK={
        new Key(0,70,8,6.5f,1.15f,.46f),
        new Key(14,73,6,5.8f,1.18f,.43f),
        new Key(27,64,3,5.1f,1.32f,.37f),
        new Key(39,57,-2,4.55f,1.05f,.32f),
        new Key(TestSequence.hit(0),82,4,6.75f,1.48f,.5f),
        new Key(53,86,6,6.25f,1.5f,.52f),
        new Key(59,90,8,5.4f,1.22f,.48f),
        new Key(TestSequence.hit(1)+1,94,10,5.95f,1.19f,.52f),
        new Key(69,87,9,5.42f,1.07f,.48f),
        new Key(TestSequence.hit(2)+1,79,5,6.15f,1.12f,.52f),
        new Key(84,73,4,6.32f,1.12f,.46f),
        new Key(97,61,-4,4.85f,.91f,.38f),
        new Key(TestSequence.hit(3),83,-1,6.32f,1.03f,.51f),
        new Key(109,86,1,5.85f,1.05f,.55f),
        new Key(117,80,5,6.25f,1.14f,.49f),
        new Key(126,69,6,5.51f,1.44f,.39f),
        new Key(TestSequence.launch(4)-4,53,-3,4.63f,1.02f,.29f),
        new Key(TestSequence.launch(4),58,-4,5.25f,.95f,.32f),
        new Key(TestSequence.hit(4),78,-2,7.28f,1.38f,.49f),
        new Key(152,86,3,8.05f,2.04f,.54f),
        new Key(158,85,5,7.42f,1.84f,.52f),
        new Key(165,74,6,5.74f,1.38f,.43f),
        new Key(TestSequence.LENGTH,66,7,6,1.16f,.44f)
    };
    static float ease(float x) {
        x=Math.max(0,Math.min(1,x));
        return x*x*(3-2*x);
    }
    private static float mix(float a,float b,float f) { return a+(b-a)*f; }

    private static Vec3d mix(Vec3d a,Vec3d b,double t) {
        return a.add(b.subtract(a).multiply(t));
    }

    // Minimum boom length for both vertical ends of a fighter, including lateral body clearance.
    private static double fit(Vec3d p,double height,double radius,Vec3d pivot,double yaw,double pitch,
                              double halfWidth,double halfHeight) {
        double x=p.x-pivot.x,z=p.z-pivot.z;
        double side=x*Math.cos(yaw)+z*Math.sin(yaw),along=z*Math.cos(yaw)-x*Math.sin(yaw);
        double min=0;
        for(int i=0;i<2;i++){
            double y=p.y-pivot.y+(i==0?-.15:height+.22);
            double depth=along*Math.cos(pitch)-y*Math.sin(pitch);
            double up=y*Math.cos(pitch)+along*Math.sin(pitch);
            min=Math.max(min,Math.max((Math.abs(side)+radius)/halfWidth,
                    (Math.abs(up)+radius*Math.abs(Math.sin(pitch)))/halfHeight)-depth+radius);
        }
        return min;
    }

    static Frame compose(Score score,float t,float axis,int side,float avoidance,Vec3d actor,Vec3d foe,
                         Vec3d lag,double foeHeight,double foeWidth,double tangent,double aspect,float strength) {
        int j=1;
        while(j<TRACK.length-1 && t>TRACK[j].tick)j++;
        Key a=TRACK[j-1],b=TRACK[j];
        float u=ease((t-a.tick)/(b.tick-a.tick));
        float yaw=axis+side*mix(78,mix(a.angle,b.angle,u),strength)+avoidance+score.at(ORBIT,t);
        float pitch=Math.max(-65,Math.min(65,mix(5,mix(a.pitch,b.pitch,u),strength)+score.at(TILT,t)));
        double lift=mix(1.35f,mix(a.lift,b.lift,u),strength)+Math.max(0,foeHeight-2)*.28;
        Vec3d pivot=mix(actor,foe,mix(.5f,mix(a.focus,b.focus,u),strength)).add(lag.multiply(strength)).add(0,lift,0);
        double h=tangent*.79,w=h*aspect;
        double y=Math.toRadians(yaw),p=Math.toRadians(pitch);
        double fit=Math.max(fit(actor,1.85,.48,pivot,y,p,w,h),
                fit(foe,foeHeight,foeWidth*.5+.11,pivot,y,p,w,h));
        float distance=mix(7.3f,mix(a.distance,b.distance,u),strength)+score.at(ZOOM,t);
        return new Frame(pivot,yaw,pitch,(float)Math.max(distance,fit));
    }

    static Vec3d lag(Vec3d actor,Vec3d foe,Vec3d past) {
        Vec3d offset=past.subtract(mix(actor,foe,.5));
        return offset.multiply(Math.min(.48,.72/Math.max(.001,offset.length())));
    }

    static Frame hands(com.lesha_top1972.basedefense.skill.HandCombo combo,float t,float axis,
                       int side,float avoid,Vec3d actor,Vec3d foe,Vec3d lag,double height,double width,
                       double tangent,double aspect,float strength){
        float coil=0,release=0,rise=0;
        for(int i=0;i<combo.clock.count();i++){
            float d=t-combo.clock.hit(i);
            float load=ease((d+(combo.provoke(i)?21:7))/(combo.provoke(i)?18:5))*(1-ease((d+2)/3));
            coil+=load*(combo.provoke(i)?1:combo.right(i)?.72f:.55f);
            release+=ease(d/2.6f)*(1-ease((d-2)/6))*(combo.provoke(i)?1:combo.right(i)?.69f:.45f);
            if(combo.vulnerability(i)>0)rise=ease((d+1)/4)*(1-ease((d-5)/7));
        }
        float yaw=axis+side*(67+strength*(18*ease(t/combo.clock.duration())-17*coil+7*release))+avoid;
        float pitch=6+strength*(5*coil-15*rise-5*release);
        var pivot=actor.lerp(foe,.47+.07*release*strength).add(lag.multiply(.55*strength))
                .add(0,1.08+Math.max(0,height-2)*.27+strength*(.24*rise-.13*coil),0);
        double y=Math.toRadians(yaw),p=Math.toRadians(pitch),h=tangent*.79,w=h*aspect;
        double fit=Math.max(fit(actor,1.85,.52,pivot,y,p,w,h),fit(foe,height,width*.5+.11,pivot,y,p,w,h));
        return new Frame(pivot,yaw,pitch,(float)Math.max(fit,3.42+strength*(1.02*release-.76*coil)));
    }

    static Frame ring(float t,float axis,int side,float avoid,Vec3d actor,Vec3d foe,Vec3d lag,
                      double height,double width,double tangent,double aspect,float strength){
        float coil=0,release=0,kick=0;
        for(int i=0;i<3;i++){
            float d=t-com.lesha_top1972.basedefense.skill.SkillTimeline.RING.hit(i);
            coil+=ease((d+12)/8)*(1-ease((d+3)/4));
            release+=(i==2?1.52f:1)*ease((d+.35f)/3)*(1-ease((d-4)/(i==2?12:7)));
            if(d>0 && d<4)kick+=(float)Math.sin(2.9*d)*(1-ease(d/4))*(i+2)*.42f;
        }
        float lift=ease((t-31)/11)*(1-ease((t-47)/10));
        float finish=ease((t-49)/11)*(1-ease((t-65)/12));
        float backswing=ease((t-25)/12)*(1-ease((t-39)/10));
        float farSide=side>0?ease((t-9)/7)*(1-ease((t-18)/8))+finish:0;
        float yaw=axis+side*(74+strength*(10*lift+19*backswing-8*coil+6*release+kick-17*finish))+avoid;
        float pitch=8+strength*(-11*lift+3*coil-4*release+kick*2.2f-9*finish+15*backswing+20*farSide);
        var center=mix(actor,foe,.48+strength*(.085*release-.10*coil)).add(lag.multiply(.34))
                .add(0,1.03+Math.max(0,height-2)*.29+strength*(.23*lift+.036*kick),0);
        double h=tangent*.82,w=h*aspect,y=Math.toRadians(yaw),p=Math.toRadians(pitch);
        double fit=Math.max(fit(actor,2.42,.92,center,y,p,w,h),fit(foe,height,width*.5+.23,center,y,p,w,h));
        return new Frame(center,yaw,pitch,(float)Math.max(fit,3.48+strength*(.88*release-.76*coil)));
    }
    static Frame storm(float t,float axis,int side,float avoid,Vec3d actor,Vec3d foe,
                       Vec3d lag,double height,double width,double tangent,double aspect,float strength){
        float draw=ease(t/13)-ease((t-13)/5),pass=ease((t-13)/5)-ease((t-19)/12);
        float rise=ease((t-37)/16)-ease((t-60)/12);
        float sweep=ease((t-62)/5)-ease((t-69)/9);
        float aim=ease((t-73)/14)-ease((t-92)/3);
        float pierce=ease((t-91)/4)-ease((t-100)/15);
        float kick=0;
        for(int i=0;i<3;i++){
            float d=t-com.lesha_top1972.basedefense.skill.SkillTimeline.STORM.hit(i);
            if(d>=0 && d<6)kick+=(.5f+.25f*i)*(float)Math.sin(d*2.43)*(1-ease(d/6));
        }
        float yaw=axis+side*(84+strength*(19*draw+6*pass+21*ease((t-23)/9)-21*rise+9*sweep-35*aim-12*pierce))+avoid;
        float pitch=5+strength*(8*draw-9*pass-11*rise+10*sweep+5*aim-6*pierce+3.1f*kick);
        Vec3d center=mix(actor,foe,.48+strength*(.11*pass-.13*rise-.16*aim+.14*pierce))
                .add(lag.multiply(.46*strength)).add(0,1.04+.85*rise+.26*Math.max(0,height-2)+.07*kick*strength,0);
        double h=tangent*.82,w=h*aspect,y=Math.toRadians(yaw),p=Math.toRadians(pitch);
        double fit=Math.max(fit(actor,2.14+1.68*rise,.86+.45*rise,center,y,p,w,h),
                fit(foe,height,width*.5+.27,center,y,p,w,h));
        return new Frame(center,yaw,pitch,(float)Math.max(fit,4.34+strength*(1.36*pass-.72*draw+.84*rise+.38*sweep-1.28*aim+1.39*pierce+.32*kick)));
    }

    static Frame rift(float t,float axis,int side,float avoid,Vec3d actor,Vec3d foe,
                      Vec3d lag,double height,double width,double tangent,double aspect,float strength) {
        float load=ease(t/18)-ease((t-18)/4), burst=ease((t-18)/5)-ease((t-23)/14);
        float coast=ease((t-23)/17);
        float raised=ease((t-24)/15)-ease((t-82)/13);
        float release=ease((t-67)/4)-ease((t-78)/17);
        float elapsed=t-68;
        float kick=elapsed<0?0:(float)Math.sin(2.22*elapsed)*(1-ease(elapsed/6));
        float flank=side>0?ease((t-18)/5)*(36+17*coast):0;
        float yaw=axis+side*(80+strength*(-22*load+10*burst+22*coast-flank))+avoid;
        yaw+=strength*raised*(axis+side*(80+14*ease((t-38)/28)+7*release)+avoid-yaw);
        // When a pursuing enemy catches up, raise the view and pivot slightly
        // across the approach line. Never move either entity for the shot.
        float close=raised*(1-ease((float)actor.subtract(foe).horizontalLength()/1.65f));
        // Keep the approach broadside as long as the attacker is in front.
        // A bounded, distance-weighted correction has no singularity at overlap.
        double a=Math.toRadians(axis);
        Vec3d toActor=actor.subtract(foe);
        double lateral=toActor.x*Math.cos(a)+toActor.z*Math.sin(a);
        float tracking=(float)Math.toDegrees(Math.atan2(-lateral,Math.max(.58,toActor.horizontalLength())));
        yaw+=strength*close*(axis+side*90+avoid+tracking-yaw);
        float pitch=6+strength*(6*load-8*burst-5*coast-4*raised+3*kick+close*14+6*release);
        Vec3d center=mix(actor,foe,.5+strength*(.06*burst-.12*load-.10*coast-.12*raised+.22*release))
                .add(lag.multiply(.4*strength)).add(0,1.02+Math.max(0,height-2)*.27+(.08*kick+.29*raised)*strength,0);
        double h=tangent*.81,w=h*aspect,y=Math.toRadians(yaw),p=Math.toRadians(pitch);
        double fit=Math.max(fit(actor,2.15+.29*raised,.78+.67*raised,center,y,p,w,h),fit(foe,height,width*.5+.25,center,y,p,w,h));
        return new Frame(center,yaw,pitch,(float)Math.max(fit,4.28+strength*(1.48*burst-.68*load-.62*coast+.16*kick+1.92*release)));
    }

    static Frame severance(float t,float axis,int side,float avoid,Vec3d actor,Vec3d foe,
                           Vec3d lag,double height,double width,double tangent,double aspect,float strength) {
        float back=ease((t-40)/12);
        float run=t<40?t-17:t-48;
        float sweep=ease((run+4)/5)-ease((run-1)/9);
        float wind=ease(t/11)-ease((t-11)/7);
        float coil=ease((t-64)/6)-ease((t-70)/3);
        float finish=ease((t-71)/3)-ease((t-74)/7);
        float impact=0;
        var timeline=com.lesha_top1972.basedefense.skill.SeveranceSequence.TIMELINE;
        for(int i=0;i<timeline.count();i++){
            float dt=t-timeline.hit(i);
            if(dt>=0 && dt<3)impact=(float)Math.sin(dt*2.65)*(1-ease(dt/3))*(i==9?1.7f:.58f);
        }
        // The far shoulder hides the raised guard from behind the helmet.
        float guard=side>0?30*ease((t-18)/8)*(1-ease((t-41)/7)):0;
        float yaw=axis+side*(73+strength*(guard-18*wind+24*back+(16-30*back)*sweep+10*coil-7*finish))+avoid;
        float pitch=6+strength*(-10*wind+9*back+(4-19*back)*sweep-12*coil-7*finish+impact);
        Vec3d center=mix(actor,foe,.49+strength*(.12*coil-.12*wind+.07*finish)).add(lag.multiply(.55*strength))
                .add(0,1.11+Math.max(0,height-2)*.27+strength*(.20*sweep-.14*wind+.05*impact),0);
        double h=tangent*.79,w=h*aspect,y=Math.toRadians(yaw),p=Math.toRadians(pitch);
        double fit=Math.max(fit(actor,2.35,.68,center,y,p,w,h),fit(foe,height,width*.5+.24,center,y,p,w,h));
        return new Frame(center,yaw,pitch,(float)Math.max(fit,4.63+strength*(1.52*sweep-.83*wind-.77*coil+1.27*finish+.10*impact)));
    }

    static Frame transition(Frame frame,float t,Vec3d eye,float yaw,float pitch,float distance) {
        return transition(frame,t,eye,yaw,pitch,distance,false);
    }

    static Frame transition(Frame frame,float t,Vec3d eye,float yaw,float pitch,float distance,boolean slice) {
        return transition(frame,t,eye,yaw,pitch,distance,slice,85);
    }

    static Frame transition(Frame frame,float t,Vec3d eye,float yaw,float pitch,float distance,boolean slice,int length) {
        boolean rift=slice && length==com.lesha_top1972.basedefense.skill.SeveranceSequence.RIFT_LENGTH;
        float weight=ease(t/(rift?12:slice?9:13))*(slice?ease((length-t)/(rift?12:7)):ease((TestSequence.LENGTH-t)/16));
        if(weight>=1)return frame;
        float angle=(float)Math.IEEEremainder(frame.yaw-yaw,360);
        return new Frame(mix(eye,frame.pivot,weight),yaw+angle*weight,
                mix(pitch,frame.pitch,weight),mix(distance,frame.distance,weight));
    }
}
