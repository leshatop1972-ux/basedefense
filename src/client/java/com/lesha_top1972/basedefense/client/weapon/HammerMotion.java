package com.lesha_top1972.basedefense.client.weapon;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static com.lesha_top1972.basedefense.client.weapon.HammerTracks.*;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;
import static com.lesha_top1972.basedefense.weapon.HammerSequence.beat;

/** Two hands, one rigid body. Local X runs out to the striking plate, Y runs along
 * the wooden core, Z runs across the cheeks. Model pixels increase downwards. */
final class HammerMotion {
    private HammerMotion(){}
    static final float EYE=30.75f,PLATE=8.6f,PEEN=-8.3f;
    private static final float ARM=8.58f;

    record Body(Matrix3f chest,Vector3f neck,Vector3f right,Vector3f left,
                Vector3f lead,Vector3f rear,Vector3f butt,Vector3f shaft,
                Vector3f face,Vector3f side,Quaternionf rotation){
        Vector3f point(float x,float y,float z){
            return new Vector3f(butt).fma(x,face).fma(y,shaft).fma(z,side);
        }
        Vector3f head(){return point(0,EYE,0);}
        Vector3f strike(boolean reverse){return point(reverse?PEEN:PLATE,EYE,0);}
        float lowest(){
            return head().y+Math.max(face.y*PLATE,face.y*PEEN)+4.45f*Math.abs(shaft.y)+4.14f*Math.abs(side.y);
        }
    }

    record Frame(float[] keys,Body body,KatanaMotion.Step legs,float hip,float depth,float plant,float weight){
        float pivot(){return keys[PIVOT];}
        float lift(){return keys[LIFT];}
        // Look under the lifted handle. Full downward look in this interval lets the
        // helmet pass through the shaft; aim still controls the blow and the camera.
        float highGuard(){return smooth((keys[ELEVATION]-27)/32)*weight;}
        float headPitch(float view){
            float guard=highGuard();
            return view*(1-.91f*guard)+DEG*(keys[PITCH]*.28f*weight-12*guard);
        }
        float headYaw(){
            float relative=keys[LOOK]-keys[TWIST];
            float limit=78;
            return DEG*(keys[TWIST]+Math.max(-limit,Math.min(limit,relative)));
        }
        Vector3f inPlayer(Vector3f point){
            return new Vector3f(point).rotateY(pivot()*DEG).add(0,-16*lift(),0);
        }
    }

    // Take a little time out of the approach and give it back after follow-through.
    // Only a confirmed impact loads the wrists. Nothing here changes the contact tick.
    static float clock(int stage,float t){
        if(stage<0)return t;
        float d=t-beat(stage).hit;
        float radius=d<0?1.65f:stage==3?3.85f:2.8f;
        float amount=stage==3?.77f:stage==2?.61f:.67f;
        return t-amount*d*(1-smooth(Math.abs(d)/radius));
    }
    static float time(int stage,float age,float contact){
        float t=clock(stage,age);
        if(stage<0 || contact<0 || age<=contact)return t;
        // The head bites into a confirmed contact. Delay only the part of the
        // arc that has not played locally, never replay the approach on high ping.
        float cut=clock(stage,contact);
        float catchUp=stage==3?2.42f:1.94f;
        float hold=stage==3?.82f:stage==1?.55f:.68f;
        return t-(t-cut)*hold*(1-smooth((age-contact)/catchUp));
    }
    static float weight(int stage,float t,float entry){
        if(stage<0)return 0;
        float rise=entry+(1-entry)*smooth(t/2.2f);
        return rise*smooth((beat(stage).length-t)/(stage==3?8:6));
    }
    static float compression(int stage,float t,float contact){
        if(stage<0 || contact<0)return 0;
        float d=t-contact;
        return pulse(d,0,.64f,2.1f)-.41f*pulse(d,.95f,2.16f,3.7f);
    }

    // Input is immutable over a render pass, including every sample used for the head trail.
    record Input(int stage,float[] entry,float carry,float aim,float speed,float cycle,float sprint,
                 float idlePhase,float armor,boolean grounded,boolean crouch,float hipBase,float depthBase,
                 float contact,float draw){
        Frame frame(float age){return frame(age,aim);}
        Frame frame(float age,float sampledAim){
            float t=time(stage,age,contact);
            boolean ring=stage==RingMotion.TRACK;
            float w=ring?RingMotion.weight(t,carry):weight(stage,t,carry);
            var v=ring?RingMotion.at(t,entry):keys(stage,t,entry);
            float walk=speed*(1-w);
            float breath=(float)Math.sin(idlePhase*.13f);
            float swing=(float)Math.sin(cycle),heel=(float)Math.cos(2*cycle);
            float relax=1-w;
            // The feet lead. The handle rises a little before the head on each walking step.
            v[TWIST]+=walk*(swing*5-7*sprint)+relax*breath*1.3f;
            v[PITCH]+=walk*(5+5*sprint)+(crouch?8:0);
            v[Y]+=walk*heel*.62f+relax*breath*.25f;
            v[X]-=walk*sprint*.82f;
            v[ELEVATION]+=walk*(6*sprint-5*(float)Math.cos(cycle*2-.72f))+relax*breath*1.65f;
            v[ROLL]+=walk*swing*5;
            v[LOOK]+=relax*2*swing*speed;
            // Taking the weapon up from the belt settles into a two-hand carry.
            float pickup=(1-smooth(draw))*relax;
            v[ELEVATION]-=pickup*24;
            v[TWIST]+=pickup*17;
            v[Y]+=pickup*.85f;
            v[REAR]+=pickup*1.1f;
            float knock=compression(stage,age,contact);
            if(stage>=0){
                float d=t-beat(stage).hit;
                float track=pulse(d,stage==3?-2.7f:-3.5f,0,3.4f);
                v[ELEVATION]-=sampledAim*track*.82f;
                v[PITCH]+=sampledAim*track*.14f;
                float load=knock*(stage==3?1.32f:1);
                v[PITCH]+=load*2.2f;
                v[REAR]+=.8f*load;
                v[Y]+=.37f*load;
                v[ELBOW]+=.19f*load;
                v[BANK]+=(stage==1?1:-1)*load*1.65f;
            }
            float lift=smooth(v[LIFT]/.28f);
            float plant=grounded?w*(1-.53f*smooth(speed/.76f)*(1-lift)):0;
            var legs=step(v[STANCE],plant,speed,grounded?1:0,crouch);
            float hip=hipBase+legs.drop();
            float depth=depthBase+v[HIP]*(crouch?.61f:1);
            Body body=solve(v,hip,depth,armor);
            return new Frame(v,body,legs,hip,depth,plant,w);
        }
    }

    private static Body solve(float[] v,float hip,float depth,float armor){
        var chest=new Matrix3f().rotateZ(v[BANK]*DEG).rotateY(v[TWIST]*DEG).rotateX(v[PITCH]*DEG);
        var neck=chest.transform(new Vector3f(0,-12,0)).add(0,hip,depth);
        var right=chest.transform(new Vector3f(-6,2,0)).add(neck);
        var left=chest.transform(new Vector3f(6,2,0)).add(neck);
        float angle=v[ELEVATION];
        float floor=23.94f+v[LIFT]*16;
        Body body=fit(chest,neck,right,left,v,angle,armor);
        // Keep the entire plate above the local floor without shrinking the iron
        // head or changing the distance between the grips. The peen can be lower.
        for(int i=0;i<9 && body.lowest()>floor+.015f;i++){
            float lever=EYE-v[REAR]-v[SPAN]*.5f;
            angle+=Math.min(24,(body.lowest()-floor)*1.08f/(DEG*Math.max(10,lever)));
            body=fit(chest,neck,right,left,v,angle,armor);
        }
        return body;
    }
    private static Body fit(Matrix3f chest,Vector3f neck,Vector3f right,Vector3f left,
                            float[] v,float elevation,float armor){
        float phi=elevation*DEG,skew=v[SKEW]*DEG,roll=v[ROLL]*DEG;
        float cp=(float)Math.cos(phi),sp=(float)Math.sin(phi);
        float cs=(float)Math.cos(skew),ss=(float)Math.sin(skew);
        Vector3f axis=new Vector3f(-cp*cs,-sp,-cp*ss);
        Vector3f tangent=new Vector3f(ss,0,-cs);
        Vector3f up=new Vector3f(sp*cs,-cp,sp*ss);
        Vector3f face=tangent.mul((float)Math.cos(roll)).fma((float)Math.sin(roll),up);
        float half=v[SPAN]*.5f;
        // Project the centre into the intersection of the two reach spheres, in chest space.
        Vector3f grip=new Vector3f(v[X],v[Y],v[Z]-armor);
        Vector3f a=new Vector3f(-6,2,0).fma(-half,axis);
        Vector3f b=new Vector3f(6,2,0).fma(half,axis);
        for(int i=0;i<12;i++){
            if(grip.distanceSquared(a)<=ARM*ARM+.0001f && grip.distanceSquared(b)<=ARM*ARM+.0001f)break;
            limit(grip,a);
            limit(grip,b);
        }
        chest.transform(grip).add(neck);
        chest.transform(axis);
        chest.transform(face);
        var side=new Vector3f(face).cross(axis);
        var orientation=new Quaternionf().setFromNormalized(new Matrix3f(face,axis,side));
        var lead=new Vector3f(grip).fma(half,axis);
        var rear=new Vector3f(grip).fma(-half,axis);
        var butt=new Vector3f(rear).fma(-v[REAR],axis);
        return new Body(chest,neck,right,left,lead,rear,butt,axis,face,side,orientation);
    }
    private static void limit(Vector3f grip,Vector3f centre){
        float distance=grip.distance(centre);
        if(distance>ARM)grip.lerp(centre,1-ARM/distance);
    }
}
