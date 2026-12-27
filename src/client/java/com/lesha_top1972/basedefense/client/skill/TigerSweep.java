package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.client.weapon.fp.FpFx;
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
    private static final FpFx FX=new FpFx(new Identifier(Basedefense.MOD_ID,"textures/fx/skill_white.png"),.5f,.5f);
    private static final float[] TILT={.64f,.83f,-.08f,0,-1.24f};
    private TigerSweep() {}

    static void render(LivingEntity actor,float delta,MatrixStack m,VertexConsumerProvider buffers) {
        float t=SkillClient.testAge(actor.getId());
        if (t<0 || actor.isInvisible()) return;
        m.push();
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-MathHelper.lerpAngleDegrees(delta,actor.prevHeadYaw,actor.headYaw)));
        VertexConsumer out=FX.translucent(buffers);
        for(int i=0;i<TestSequence.COUNT;i++) {
            float d=t-TestSequence.hit(i);
            float run=t-TestSequence.launch(i);
            if (i==0 || i>=3) {
                float load=unit((t-(i==0?4:i==3?54:75))/(i==0?21f:i==3?9f:5f))*unit(1-run/4);
                if(load>0) charge(m,out,t,load,i);
            }
            if(run>=0 && d<2) wake(m,out,unit(run/1.2f)*unit((2-d)/3),i);
            if(d>=-3 && d<(i==4?9:6)) {
                if(i==3) lance(m,out,d);
                else arc(m,out,i,d);
            }
        }
        m.pop();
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

    private static void arc(MatrixStack m,VertexConsumer vc,int i,float d) {
        float life=unit((d+3)/1.1f)*unit(1-(d-2)/(i==4?7:4));
        float head=Math.min(1.85f,d*(i==4?.47f:.60f));
        float tail=Math.max(-1.88f,head-3.22f*life);
        float radius=(i==4?3.34f:i==0?2.95f:2.52f)+.055f*d;
        float[] black=ink(.9f*life),blood=red(.98f*life),light=gold(life);
        float[] transparent=ink(0);
        Vector3f inner=null,mid=null,edge=null,outer=null;
        for(int j=0;j<=36;j++) {
            float u=j/36f,angle=tail+(head-tail)*u;
            float w=(float)Math.sin(Math.PI*u)*life*(i==4?1.26f:i==0?1.04f:.84f);
            float tooth=(j%5==2?.46f:.08f)*(float)Math.sin(j*1.7+i);
            Vector3f a=bank(i,angle,radius,w*(1.22f+tooth));
            Vector3f b=bank(i,angle,radius,w*.75f);
            Vector3f c=bank(i,angle,radius,w*.19f);
            Vector3f e=point(i,angle,radius,0);
            if(j>0) {
                FX.quadA(vc,m,inner,mid,b,a,transparent,black,black,transparent);
                FX.quadA(vc,m,mid,edge,c,b,black,blood,blood,black);
                FX.quadA(vc,m,edge,outer,e,c,blood,light,light,blood);
                if(j%4==2) {
                    Vector3f rake=bank(i,angle-.46f,radius,w*(1.58f+tooth));
                    blade(m,vc,b,rake,.102f*w,black,blood);
                }
                if(j%3==0) {
                    Vector3f tip=point(i,angle-.33f,radius+w*(.26f+tooth),.09f);
                    blade(m,vc,e,tip,.043f*life,blood,light);
                }
            }
            inner=a; mid=b; edge=c; outer=e;
        }
    }

    private static void blade(MatrixStack m,VertexConsumer vc,Vector3f a,Vector3f b,float width,float[] dark,float[] hot) {
        Vector3f p=new Vector3f(a).lerp(b,.36f);
        Vector3f w=new Vector3f(width,width*.36f,0);
        FX.quadA(vc,m,a,new Vector3f(p).add(w),b,new Vector3f(p).sub(w),dark,hot,dark,hot);
        w.set(0,width,-width*.45f);
        FX.quadA(vc,m,a,new Vector3f(p).add(w),b,new Vector3f(p).sub(w),dark,hot,dark,hot);
    }

    private static void charge(MatrixStack m,VertexConsumer vc,float t,float k,int i) {
        float[] dark=ink(0),hot=gold(k),blood=red(k);
        for(int j=0;j<21;j++) {
            float u=(t*.063f+j*.381966f)%1;
            float a=j*2.4f+t*.045f;
            float x=(float)Math.cos(a),z=(float)Math.sin(a);
            float r=(1-u)*1.26f+.47f;
            Vector3f start=new Vector3f(x*r,.05f+u*.46f,z*r);
            Vector3f end=new Vector3f(x*r*.64f,start.y+k*(.65f+.28f*(j%5)),z*r*.68f-.28f);
            blade(m,vc,start,end,.068f*k*(float)Math.sin(Math.PI*u),dark,j%4==0?hot:blood);
        }
        if(k>.63f) {
            float h=i==4?2.03f:i==3?.85f:1.45f;
            float span=(k-.63f)*5;
            blade(m,vc,new Vector3f(-span-.4f,h,.42f),new Vector3f(1.6f*span,h,.42f),.045f*k,dark,hot);
        }
    }

    private static void wake(MatrixStack m,VertexConsumer vc,float k,int i) {
        float[] trail=ink(0),fire=red(k),core=gold(k);
        for(int j=0;j<14;j++) {
            float x=(j%2==0?-1:1)*(.42f+.11f*(j%4));
            float y=.13f+j*.113f;
            blade(m,vc,new Vector3f(x,y,.36f),new Vector3f(x*1.55f,y*.79f,-k*(1.75f+.5f*((j+i)%5))),
                    k*(j%3==0?.085f:.036f),trail,j%4==1?core:fire);
        }
    }

    private static void lance(MatrixStack m,VertexConsumer vc,float d) {
        float k=unit((d+3)/2)*unit((6-d)/4);
        float[] black=ink(k),fire=red(k),core=gold(k);
        for(int j=0;j<12;j++) {
            float a=j*2.39996f+d*.18f;
            float x=(float)Math.cos(a),y=(float)Math.sin(a);
            float r=.65f+.18f*(j%3);
            Vector3f base=new Vector3f(x*r,1+y*r,-.68f);
            Vector3f tip=new Vector3f(x*.12f,1+y*.12f,1+3.8f*unit((d+3)/3));
            blade(m,vc,base,tip,.15f*k,black,fire);
            blade(m,vc,new Vector3f(base).mul(.95f),tip,.045f*k,fire,core);
        }
    }
}
