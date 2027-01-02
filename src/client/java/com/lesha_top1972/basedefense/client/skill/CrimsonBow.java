package com.lesha_top1972.basedefense.client.skill;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import static com.lesha_top1972.basedefense.skill.CrimsonScore.*;
import static com.lesha_top1972.basedefense.client.skill.TigerCamera.ease;

/** Both ends of the string meet the drawing hand. The grip stays on the other fist. */
final class CrimsonBow {
    private static final float[][] KEYS={
        {0, 4,9,0,1,0,-1,1,0,0, 2,6,-4,-1,6,-5},
        {5,17,-12,-8,3,1,-3,2,2,0, 5,4,-6,-3,4,-6},
        {10,11,16,5,2,0,-5,3,0,1, 5,-2,-8,-5,-3,-7},
        {15,-4,27,7,1,0,-5,4,0,1, 4,-4,-8,-4,-4,-8},
        {24,4,48,1,2,-1,-5,4,0,0, 2,-2,-9,-4,-2,-9},
        {31,8,58,-5,3,-1,-5,4,0,0, 1,-2,-9,-3,-2,-9},
        {39,7,60,-6,3,-1,-5,4,0,0, 1,-2,-9,-3,-2,-9},
        {42,5,63,-7,3,-1,-5,4,0,0, 0,-2,-9,-3,-2,-9},
        {43,6,61,-6,3,-1,-5,4,0,0, 0,-2,-9,-3,-2,-9},
        {45,-6,73,-12,2,1,-5,4,0,1, -6,-3,-3,-2,-1,-9},
        {48,-4,64,-8,2,1,-5,4,0,1, -6,-2,1,-3,-1,-8},
        {53,5,46,-4,2,0,-4,3,0,1, -3,2,-3,-2,2,-8},
        {60,0,0,0,0,0,0,0,0,0, 0,9,-2,0,9,-2}
    };
    static float[] pose(float t){
        int i=1;
        while(i<KEYS.length-1 && KEYS[i][0]<t)i++;
        var a=KEYS[i-1];var b=KEYS[i];
        float[] v=new float[a.length];
        float k=ease((t-a[0])/(b[0]-a[0]));
        for(int j=1;j<v.length;j++)v[j]=a[j]+k*(b[j]-a[j]);
        return v;
    }
    static void draw(SkillRig.St st,float t,MatrixStack m,VertexConsumerProvider buffers){
        geometry(st,t,CrimsonFx.mesh(m,buffers)::rod);
    }
    interface Rod {void rod(Vector3f a,Vector3f b,float size,int color);}
    static void geometry(SkillRig.St st,float t,Rod mesh){
        var grip=st.l.t;
        float draw=ease((t-8)/22)*(1-ease((t-RELEASE)/1.45f));
        float tilt=.44f-.36f*ease(t/16)+.34f*ease((t-43)/8);
        var notch=new Vector3f(grip).add(0,0,4).lerp(st.r.t,ease((t-4)/6)*(1-ease((t-RELEASE)/1.1f)));
        for(int side:new int[]{-1,1}){
            Vector3f a=grip;
            for(int j=1;j<=5;j++){
                float y=side*j*(2.35f-.46f*draw);
                var b=new Vector3f(grip).add(y*tilt,y,j*j*(.155f+.105f*draw));
                mesh.rod(a,b,1.04f-j*.096f,j==1?0x4b261b:j==5?0xf6c979:0xb2783e);
                a=b;
            }
            mesh.rod(a,notch,.105f,draw>.85f?0xff6573:0xffecc9);
        }
        if(t>=6 && t<RELEASE){
            var tip=new Vector3f(grip).add(0,-1,-4);
            mesh.rod(notch,tip,.19f,0xe9b286);
            mesh.rod(tip,new Vector3f(tip).add(0,0,-2),.68f,0xff2741);
        }
    }

    static TigerCamera.Frame frame(boolean bow,float t,float axis,int side,float avoid,Vec3d p,Vec3d foe,float strength){
        if(bow){
            float fan=ease((t-4)/21),aim=ease((t-26)/15),shot=ease((t-43)/3)*(1-ease((t-48)/10));
            float angle=side*(24+34*fan-49*aim+7*shot)*strength;
            var at=p.add(0,1.95+.51*fan,0).lerp(foe.add(0,1,0),Math.min(.18,1.1/Math.max(1,p.distanceTo(foe))));
            return new TigerCamera.Frame(at,axis+angle+avoid,7+strength*(9*fan-12*aim+3*shot),
                    6.42f+strength*(1.44f*fan-1.29f*aim+.93f*shot));
        }
        int i=index(t);
        float d=t-FEAST.hit(i);
        float coil=ease((d+7)/5)*(1-ease((d+2)/2)),snap=ease(d/2)*(1-ease((d-2)/4));
        float orbit=ease((t-29)/23),finish=ease((t-70)/15);
        float angle=65+strength*(27*orbit-34*finish-8*coil+6*snap);
        float lift=1.14f+strength*(.51f*ease((t-76)/9)*(1-ease((t-85)/4))-.12f*coil);
        float range=4.22f+strength*(.8f*snap-.23f*coil+.68f*finish+.67f*coil*(i==3 || i==6?1:0));
        return new TigerCamera.Frame(p.lerp(foe,.48).add(0,lift,0),axis+side*angle+avoid,
                7+strength*(7*coil-5*snap-8*finish),(float)Math.max(range,p.distanceTo(foe)*.82+1));
    }
}
