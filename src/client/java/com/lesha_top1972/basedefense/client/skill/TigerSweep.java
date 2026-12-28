package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.client.weapon.fp.FpFx;
import com.lesha_top1972.basedefense.client.weapon.CleaverMotion;
import com.lesha_top1972.basedefense.skill.TestSequence;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Vector3f;

/** Pose-driven foreground of the attack. Independent of hit confirmation and particle settings. */
final class TigerSweep {
    private static final Identifier WHITE=new Identifier(Basedefense.MOD_ID,"textures/fx/skill_white.png");
    private static final FpFx FX=new FpFx(WHITE,.5f,.5f);
    private static VertexConsumer luminous(VertexConsumerProvider buffers){
        return buffers.getBuffer(net.minecraft.client.render.RenderLayer.getEntityTranslucentEmissive(WHITE));
    }
    private static final float[] TILT={.93f,1.05f,-.26f,0,1.18f};
    private TigerSweep() {}

    interface Canvas {
        void quad(Vector3f a,Vector3f b,Vector3f c,Vector3f d,float[] ca,float[] cb,float[] cc,float[] cd);
    }

    private record Echo(float time,net.minecraft.util.math.Vec3d at,float yaw,java.util.List<Vector3f[]> mesh) {}
    private static final java.util.Map<LivingEntity,java.util.ArrayDeque<Echo>> ECHOES=new java.util.WeakHashMap<>();
    static boolean running(float t) {
        for(int i=0;i<TestSequence.COUNT;i++) if(t>=TestSequence.launch(i) && t<TestSequence.hit(i))return true;
        return false;
    }
    private static void echoes(LivingEntity actor,float t,float delta,MatrixStack m,VertexConsumer out) {
        var trail=ECHOES.computeIfAbsent(actor,e->new java.util.ArrayDeque<>());
        if(!trail.isEmpty() && (t<trail.getLast().time ||
                actor.getLerpedPos(delta).squaredDistanceTo(trail.getLast().at)>36))trail.clear();
        var position=actor.getLerpedPos(delta);
        var score=Score.live(com.lesha_top1972.basedefense.skill.Skill.STRENGTH_TEST);
        float life=3.6f+score.at(Score.Lane.TRAIL,t)*2;
        while(!trail.isEmpty() && t-trail.getFirst().time>=life)trail.removeFirst();
        for(Echo echo:trail) {
            var offset=echo.at.subtract(position);
            if(offset.lengthSquared()<.16 || offset.lengthSquared()>36)continue;
            m.push();
            m.translate(offset.x,offset.y,offset.z);
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-echo.yaw));
            float alpha=.31f*(1-(t-echo.time)/life);
            float[] hot=red(alpha),dark=ink(alpha*.62f);
            for(var q:echo.mesh)FX.quadA(out,m,q[0],q[1],q[2],q[3],hot,dark,dark,hot);
            m.pop();
        }
        if(running(t) && (trail.isEmpty() || t-trail.getLast().time>=1.35f)) {
            trail.addLast(new Echo(t,position,MathHelper.lerpAngleDegrees(delta,actor.prevHeadYaw,actor.headYaw),
                    Rehearsal.silhouette(score,t)));
        }
    }

    static void render(LivingEntity actor,float delta,MatrixStack m,VertexConsumerProvider buffers) {
        float t=SkillClient.testAge(actor.getId());
        if (t<0 || actor.isInvisible()) return;
        echoes(actor,t,delta,m,FX.translucent(buffers));
        m.push();
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-MathHelper.lerpAngleDegrees(delta,actor.prevHeadYaw,actor.headYaw)));
        VertexConsumer out=luminous(buffers);
        swing(t,Score.live(com.lesha_top1972.basedefense.skill.Skill.STRENGTH_TEST),
                (a,b,c,d,e,f,g,h)->FX.quadA(out,m,a,b,c,d,e,f,g,h));
        m.pop();
    }

    // The studio assumes a successful hit. In a fight only the server can start the second pass.
    static void draw(float t,Score score,Canvas sink) {
        swing(t,score,sink);
        for(int i=0;i<TestSequence.COUNT;i++){
            float d=t-TestSequence.hit(i);
            if(d>=0 && d<15)contact(colored(t,score,sink),i,d);
        }
    }

    private static Canvas colored(float t,Score score,Canvas sink) {
        float scale=1+score.at(Score.Lane.SCALE,t),alpha=1+score.at(Score.Lane.FLARE,t);
        float hue=score.at(Score.Lane.HUE,t)/360;
        if(scale==1 && alpha==1 && hue==0)return sink;
        return (a,b,c,d,e,f,g,h)->sink.quad(new Vector3f(a).mul(scale),new Vector3f(b).mul(scale),
                new Vector3f(c).mul(scale),new Vector3f(d).mul(scale),
                tint(e,alpha,hue),tint(f,alpha,hue),tint(g,alpha,hue),tint(h,alpha,hue));
    }

    static void impact(int i,float age,MatrixStack m,VertexConsumerProvider buffers){
        VertexConsumer vc=luminous(buffers);
        var score=Score.live(com.lesha_top1972.basedefense.skill.Skill.STRENGTH_TEST);
        contact(colored(TestSequence.hit(i)+age,score,
                (a,b,c,d,e,f,g,h)->FX.quadA(vc,m,a,b,c,d,e,f,g,h)),i,age);
    }

    private static void contact(Canvas out,int i,float d){
        if(d<8 && (i==0||i>=3))rupture(out,i,d);
        if(i==4 && d>=1 && d<15)eruption(out,d-1);
        if(d<9)flare(out,i,d);
    }

    static void swing(float t,Score score,Canvas sink) {
        Canvas out=colored(t,score,sink);
        for(int i=0;i<TestSequence.COUNT;i++) {
            float d=t-TestSequence.hit(i);
            float run=t-TestSequence.launch(i);
            if (i==0 || i>=3) {
                float load=unit((TestSequence.poseTime(t)-(i==0?4:i==3?54:75))/(i==0?21f:i==3?9f:5f))*unit(1-run/4);
                if(load>0) charge(out,t,load,i,score);
            }
            float tail=2+2*score.at(Score.Lane.TRAIL,t);
            if(run>=0 && d<tail) wake(out,unit(run/1.2f)*unit((tail-d)/(tail+1)),i);
            if(d>=-3 && d<(i==4?11:6)) {
                if(i==3) lance(out,d);
                else arc(out,i,d,score);
            }
        }
    }

    private static float[] tint(float[] c,float alpha,float hue) {
        if (alpha==1 && hue==0) return c;
        float[] hsv=java.awt.Color.RGBtoHSB((int)(255*c[0]),(int)(255*c[1]),(int)(255*c[2]),null);
        int rgb=java.awt.Color.HSBtoRGB(hsv[0]+hue,hsv[1],hsv[2]);
        return new float[]{(rgb>>16&255)/255f,(rgb>>8&255)/255f,(rgb&255)/255f,unit(alpha*c[3])};
    }

    private static float unit(float f) { return Math.max(0,Math.min(1,f)); }
    private static float[] ink(float a) { return new float[]{.105f,.003f,.015f,a}; }
    private static float[] red(float a) { return new float[]{1,.022f,.043f,a}; }
    private static float[] gold(float a) { return new float[]{1,.83f,.32f,a}; }

    // Local +Z is forward, +X is the wielder's left. Each point is in a different cut plane.
    static Vector3f point(int i,float angle,float radius,float lift) {
        float side=(float)Math.sin(angle)*radius*(i==1?-1:1);
        float x=side*(float)Math.cos(TILT[i]);
        float y=1.13f+side*(float)Math.sin(TILT[i])+lift;
        return new Vector3f(x,y,.16f+radius*(float)Math.cos(angle));
    }

    // A flat annulus disappears edge-on. Bank the inner edge out of the cut plane.
    private static Vector3f bank(int i,float angle,float radius,float depth) {
        return point(i,angle,radius-.68f*depth,0)
                .add((float)Math.sin(TILT[i])*depth,-(float)Math.cos(TILT[i])*depth,0);
    }

    // Compress the lower part into a skid along the floor. Keep a small separation between layers.
    private static Vector3f floor(Vector3f p) {
        if(p.y<.48f) {
            float depth=.48f-p.y;
            p.y=.035f+.445f/(1+depth*2.25f);
            p.z+=depth*.39f;
        }
        return p;
    }

    private static void arc(Canvas sink,int i,float d,Score score) {
        Canvas vc=(a,b,c,e,f,g,h,k)->sink.quad(floor(new Vector3f(a)),floor(new Vector3f(b)),
                floor(new Vector3f(c)),floor(new Vector3f(e)),f,g,h,k);
        float life=unit((d+3)/1.1f)*unit(1-(d-2)/(i==4?9:4));
        // Project the rigid edge into the authored plane. The wider painted arc follows
        // the hand through its hold and stops growing once the blade has passed the target.
        var pose=CleaverMotion.sampleTest(score,TestSequence.hit(i)+Math.min(d,i==4?5:3.5f),false);
        var axis=CleaverMotion.edge(pose,1).sub(CleaverMotion.edge(pose,0));
        float across=(float)(axis.x*Math.cos(TILT[i])+axis.y*Math.sin(TILT[i]))*(i==1?-1:1);
        float head=Math.max(-1.86f,Math.min(1.85f,(float)Math.atan2(across,axis.z)));
        float tail=Math.max(-1.88f,head-3.22f*life);
        float radius=(i==4?4.48f:i==0?3.3f:i==1?2.72f:3.08f)+.045f*d;
        float[] black=ink(.9f*life),blood=red(.98f*life),light=gold(life);
        float[] transparent=ink(0);
        float[] core={1,.96f,.72f,life};
        Vector3f inner=null,mid=null,edge=null,outer=null;
        for(int j=0;j<=36;j++) {
            float u=j/36f,angle=tail+(head-tail)*u;
            float w=(float)Math.sin(Math.PI*u)*life*(i==4?1.52f:i==0?1.04f:.84f);
            float tooth=(j%5==2?.46f:.08f)*(float)Math.sin(j*1.7+i);
            Vector3f a=bank(i,angle,radius,w*(1.22f+tooth));
            Vector3f b=bank(i,angle,radius,w*.75f);
            Vector3f c=bank(i,angle,radius,w*.19f);
            Vector3f e=point(i,angle,radius,0);
            if(j>0) {
                vc.quad(inner,mid,b,a,transparent,black,black,transparent);
                vc.quad(mid,edge,c,b,black,blood,blood,black);
                vc.quad(edge,outer,e,c,blood,light,light,blood);
                // Detached, broken gold edge. Let the heavier cuts carry a second filament.
                if(j>3 && j<34 && j%11!=0){
                    var x=new Vector3f(outer).lerp(edge,-.35f);
                    var y=new Vector3f(e).lerp(c,-.35f);
                    vc.quad(outer,x,y,e,light,core,core,light);
                    if((i==0 || i==4) && j%7!=0){
                        var a1=new Vector3f(outer).lerp(edge,-1.05f);
                        var b1=new Vector3f(e).lerp(c,-1.05f);
                        vc.quad(a1,new Vector3f(a1).lerp(x,.25f),new Vector3f(b1).lerp(y,.25f),b1,
                                blood,light,light,blood);
                    }
                }
                if(j%4==2) {
                    Vector3f rake=bank(i,angle-.46f,radius,w*(1.58f+tooth));
                    blade(vc,b,rake,.102f*w,black,blood);
                }
                if(j%3==0) {
                    Vector3f tip=point(i,angle-.33f,radius+w*(.26f+tooth),.09f);
                    blade(vc,e,tip,.043f*life,blood,light);
                }
            }
            inner=a; mid=b; edge=c; outer=e;
        }
    }

    private static void blade(Canvas vc,Vector3f a,Vector3f b,float width,float[] dark,float[] hot) {
        Vector3f p=new Vector3f(a).lerp(b,.36f);
        Vector3f w=new Vector3f(width,width*.36f,0);
        vc.quad(a,new Vector3f(p).add(w),b,new Vector3f(p).sub(w),dark,hot,dark,hot);
        w.set(0,width,-width*.45f);
        vc.quad(a,new Vector3f(p).add(w),b,new Vector3f(p).sub(w),dark,hot,dark,hot);
    }

    private static void charge(Canvas vc,float t,float k,int i,Score score) {
        float[] dark=ink(0),hot=gold(k),blood=red(k);
        for(int j=0;j<21;j++) {
            float u=(t*.063f+j*.381966f)%1;
            float a=j*2.4f+t*.045f;
            float x=(float)Math.cos(a),z=(float)Math.sin(a);
            float r=(1-u)*1.26f+.47f;
            Vector3f start=new Vector3f(x*r,.05f+u*.46f,z*r);
            Vector3f end=new Vector3f(x*r*.64f,start.y+k*(.65f+.28f*(j%5)),z*r*.68f-.28f);
            blade(vc,start,end,.068f*k*(float)Math.sin(Math.PI*u),dark,j%4==0?hot:blood);
        }
        // Ignite along the bevel, including the plunge from the high guard to the low coil.
        var pose=CleaverMotion.sampleTest(score,t,false);
        var root=CleaverMotion.edge(pose,0);
        var point=CleaverMotion.edge(pose,1);
        for(int j=0;j<14;j++) {
            float u=(t*.109f+j*.381966f)%1, a=j*2.4f;
            float r=.07f+.14f*(1-u);
            float flicker=k*(float)Math.sin(Math.PI*u);
            var base=new Vector3f(root).lerp(point,(j+.5f)/14)
                    .add((float)Math.cos(a)*r,0,(float)Math.sin(a)*r);
            var tip=new Vector3f(base).add(.15f*(float)Math.sin(a+u*4),
                    (i==3?.37f:i==4?.93f:.65f)*flicker,-flicker*(i==3?.89f:.34f));
            blade(vc,base,tip,.15f*flicker,dark,blood);
            blade(vc,base,new Vector3f(base).lerp(tip,.74f),.065f*flicker,blood,hot);
        }
        if(k>.63f) {
            float span=(k-.63f)*(i==4?5:3);
            var flash=new Vector3f(root).lerp(point,.84f);
            blade(vc,new Vector3f(flash).add(-span,0,0),new Vector3f(flash).add(span,0,0),.045f*k,dark,hot);
            blade(vc,new Vector3f(flash).add(0,0,-span),new Vector3f(flash).add(0,0,span),.065f*k,blood,hot);
        }
    }

    private static void wake(Canvas vc,float k,int i) {
        float[] trail=ink(0),fire=red(k),core=gold(k);
        for(int j=0;j<14;j++) {
            float x=(j%2==0?-1:1)*(.42f+.11f*(j%4));
            float y=.13f+j*.113f;
            blade(vc,new Vector3f(x,y,.36f),new Vector3f(x*1.55f,y*.79f,-k*(1.75f+.5f*((j+i)%5))),
                    k*(j%3==0?.085f:.036f),trail,j%4==1?core:fire);
        }
    }

    // Outward wave and broken ground, expanding from the blade crossing.
    // Split the hot front into an ink silhouette, glowing fissures and late flying embers.
    private static void flare(Canvas out,int i,float d) {
        float life=unit(1-d/(i==4?9f:i==0||i==3?7f:5f));
        if(life==0)return;
        float size=(i==4?4.8f:i==3?3.9f:i==0?3.25f:2.45f)*(1-.84f*life*life*life);
        var center=new Vector3f(0,i==4?.18f:1.07f,1.72f);
        for(int j=0;j<27;j++){
            float angle=j*2.39996f+i*.8f;
            float y=(float)Math.sin(angle),z=(float)Math.cos(angle);
            if(i==4)y=Math.abs(y)+.1f;
            if(i==3){y*=.39f;z*=1.38f;}
            var dir=new Vector3f(.24f*(j%5-2),y,z);
            float reach=size*(.54f+.14f*(j%6));
            var a=floor(new Vector3f(center).fma(reach*(1-life)*.92f,dir));
            var b=floor(new Vector3f(center).fma(reach,dir));
            float w=life*(j%3==0?.32f:.145f);
            blade(out,a,b,w*1.45f,ink(0),ink(.95f*life));
            blade(out,a,new Vector3f(a).lerp(b,.93f),w,red(.18f*life),red(life));
            if(j%3!=1)blade(out,a,new Vector3f(a).lerp(b,.77f),w*.42f,red(0),gold(life));
            var spark=new Vector3f(b).fma(.35f*d,dir);
            spark.y-=.026f*d*d;
            if(spark.y>.1f)blade(out,spark,new Vector3f(spark).fma(.32f,dir),.057f*life,red(life),gold(life));
        }
    }

    // A second, slower pressure front travels along the floor and peels upward behind the cut.
    private static void eruption(Canvas out,float age) {
        for(int j=-6;j<=6;j++) {
            float t=age-.55f*Math.abs(j);
            if(t<=0 || t>=10)continue;
            float rise=1-(float)Math.pow(1-unit(t/4),3);
            float fade=unit((10-t)/7);
            float z=1.72f+j*.49f, x=.32f*(float)Math.sin(j*4.7);
            var root=new Vector3f(x,.06f,z);
            var tip=new Vector3f(x*2,rise*(4.65f-.52f*Math.abs(j)+x),z+.95f*rise+j*.24f);
            var base=new Vector3f(root).lerp(tip,1-fade);
            float w=(.32f+.13f*(j%2==0?1:0))*fade;
            blade(out,base,tip,w*1.6f,ink(0),ink(.94f*fade));
            blade(out,base,new Vector3f(base).lerp(tip,.92f),w,red(.22f*fade),red(fade));
            blade(out,base,new Vector3f(base).lerp(tip,.76f),w*.43f,gold(.46f*fade),gold(fade));
        }
    }

    private static void rupture(Canvas out,int strike,float d) {
        float f=d/8, fade=(1-f)*(1-f);
        float r=(1-(1-f)*(1-f))*(strike==4?4.4f:2.5f)+.22f;
        float[] ash=ink(0),flame=red(fade),light=gold(fade);
        // Broken, directional impact rays. The hot centre lasts less than the sweeping edge.
        if(d<4) for(int j=0;j<17;j++) {
            float a=j*2.39996f+strike,reach=(.55f+.32f*(j%5))*(.42f+d*.27f);
            var axis=new Vector3f((float)Math.cos(a),(float)Math.sin(a),.38f*(j%3-1));
            var o=new Vector3f(0,1,1.72f);
            blade(out,new Vector3f(o).fma(reach*.18f,axis),floor(new Vector3f(o).fma(reach,axis)),
                    (.14f-.032f*d)*(j%3==0?1:.45f),ash,j%2==0?light:flame);
        }
        for(int j=0;j<32;j++) {
            float a=j*.19634954f,b=a+.188f;
            float x=(float)Math.cos(a),z=(float)Math.sin(a),u=(float)Math.cos(b),v=(float)Math.sin(b);
            float width=.15f*fade+.015f,y=strike==3?1:.06f;
            Vector3f center=new Vector3f(0,y,1.72f);
            Vector3f p=new Vector3f(x,0,z),q=new Vector3f(u,0,v);
            if(strike==3) {p.set(x,z,0);q.set(u,v,0);}
            if(j%6!=1)out.quad(new Vector3f(center).fma(r-width,p),new Vector3f(center).fma(r,p),
                    new Vector3f(center).fma(r,q),new Vector3f(center).fma(r-width,q),ash,light,flame,ash);
            if(strike!=3 && j%2==0) {
                Vector3f foot=new Vector3f(center).fma(.23f*r,p);
                Vector3f kink=new Vector3f(foot).fma(r*.5f,q);
                blade(out,foot,kink,.072f*fade,flame,light);
                blade(out,kink,new Vector3f(center).fma(r,p),.045f*fade,flame,light);
                if(strike==4) {
                    Vector3f top=new Vector3f(foot).fma(.35f*r,p);
                    top.y+=(.6f+.34f*(j%7))*unit(d*1.4f);
                    blade(out,foot,top,.15f*fade,ash,flame);
                }
            }
        }
    }

    private static void lance(Canvas vc,float d) {
        float k=unit((d+3)/2)*unit((6-d)/4);
        float[] black=ink(k),fire=red(k),core=gold(k);
        for(int j=0;j<12;j++) {
            float a=j*2.39996f+d*.18f;
            float x=(float)Math.cos(a),y=(float)Math.sin(a);
            float r=.65f+.18f*(j%3);
            Vector3f base=new Vector3f(x*r,1+y*r,-.68f);
            Vector3f tip=new Vector3f(x*.12f,1+y*.12f,1+3.8f*unit((d+3)/3));
            blade(vc,base,tip,.15f*k,black,fire);
            blade(vc,new Vector3f(base).mul(.95f),tip,.045f*k,fire,core);
        }
    }
}
