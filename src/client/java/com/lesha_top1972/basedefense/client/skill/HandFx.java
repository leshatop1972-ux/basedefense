package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.client.weapon.fp.FpFx;
import com.lesha_top1972.basedefense.skill.HandStrike;
import com.lesha_top1972.basedefense.skill.Skill;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.Identifier;
import org.joml.Vector3f;
import java.util.ArrayDeque;

/** Trails belong to the moving fists. Only a confirmed hit leaves a world-space imprint. */
final class HandFx {
    private static final FpFx FX=new FpFx(new Identifier("basedefense","textures/fx/skill_white.png"),.5f,.5f);
    private record Hit(Skill skill,int i,Vec3d pos,float yaw,float born){}
    private static final ArrayDeque<Hit> hits=new ArrayDeque<>();
    private static ClientWorld world;

    static void init(){
        ClientPlayNetworking.registerGlobalReceiver(HandStrike.FX,(c,h,b,s)->{
            Skill skill=Skill.byOrdinal(b.readUnsignedByte());
            int i=b.readUnsignedByte();
            Vec3d at=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());
            float yaw=b.readFloat();
            c.execute(()->{
                if(c.getNetworkHandler()!=h || c.world==null || skill==null || skill.hands==null
                        || i>=skill.hands.clock.count())return;
                if(world!=c.world){hits.clear();world=c.world;}
                if(hits.size()>=32)hits.removeFirst();
                hits.addLast(new Hit(skill,i,at,yaw,SkillClient.now()));
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(c.world!=world){hits.clear();world=null;}
            while(!hits.isEmpty() && SkillClient.now()-hits.peekFirst().born>=12)hits.removeFirst();
        });
        WorldRenderEvents.AFTER_ENTITIES.register(ctx->{
            if(hits.isEmpty() || ctx.consumers()==null || world!=ctx.world())return;
            var m=ctx.matrixStack();
            var vc=FX.buffer(ctx.consumers());
            for(var hit:hits){
                Vec3d d=hit.pos.subtract(ctx.camera().getPos());
                float t=SkillClient.now()-hit.born;
                if(d.lengthSquared()>1600 || t<0 || t>=12)continue;
                m.push();
                m.translate(d.x,d.y,d.z);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-hit.yaw));
                impact(m,vc,hit,t);
                m.pop();
            }
        });
    }
    private static float[] color(int rgb,float k){
        return new float[]{(rgb>>16&255)*k/255,(rgb>>8&255)*k/255,(rgb&255)*k/255};
    }
    private static final float[] BLACK={0,0,0};
    private static Vector3f polar(double a,float radius,float z){
        return new Vector3f((float)Math.cos(a)*radius,(float)Math.sin(a)*radius,z);
    }
    private static void arc(MatrixStack m,VertexConsumer vc,double angle,double length,float r,float width,
                            float depth,int rgb,float gain){
        float[] edge=color(rgb,gain);
        Vector3f p=polar(angle,r,0),q=p;
        for(int i=1;i<=20;i++){
            float u=i*.05f;
            double a=angle+length*u;
            float w=width*4*u*(1-u);
            Vector3f x=polar(a,r+w,depth*u),y=polar(a,r-w,depth*u);
            FX.quad(vc,m,p,x,y,q,edge,edge,BLACK,BLACK);
            p=x;q=y;
        }
    }
    private static void impact(MatrixStack m,VertexConsumer vc,Hit h,float t){
        boolean echo=h.skill.hands.provoke(h.i),rise=h.skill.hands.vulnerability(h.i)>0;
        boolean hook=h.skill.hands.right(h.i);
        float fade=1-t/12, spread=1-fade*fade*fade;
        float size=echo?1.62f:hook?1.19f:.92f;
        m.scale(size,size,size);
        int ink=h.skill.color,light=echo?0xff85fa:rise?0xefbcff:0xffbf88;
        if(t<4)FX.star(vc,m,new Vector3f(),.48f+.11f*t,1-t/4,1,.78f,.96f);
        // Swept wedge in the plane of the arm, followed by a torn transverse shock ring.
        m.push();
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rise?0:hook?74:24));
        if(rise)m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(80));
        if(rise)m.translate(-.72,.12,0);
        double phase=rise?-2.6+spread*2.1:hook?-3.4+spread:1.1-spread;
        arc(m,vc,phase,3.8f,.24f+spread*.74f,.22f*fade,.13f,ink,fade);
        arc(m,vc,phase+.63,3.12,.28f+spread*.78f,.062f*fade,.13f,light,fade);
        m.pop();
        arc(m,vc,spread*2,5.4,.13f+spread*.86f,.09f*fade,.34f,0xda59fa,fade*.8f);
        if(echo){
            m.translate(0,0,.72*spread);
            arc(m,vc,-spread*3,5.8,.21f+spread*1.17f,.17f*fade,.1f,0x5bcfff,fade);
            arc(m,vc,spread*4,4.3,.05f+spread*.94f,.21f*fade,.5f,light,fade);
        }
        int count=echo?24:13;
        for(int j=0;j<count;j++){
            double a=j*2.4+h.i*.82;
            float r=.08f+spread*(.58f+.19f*(j%5)),z=spread*((j%4)*.28f-.31f);
            float w=(j%3==0?.14f:.048f)*fade;
            Vector3f p=polar(a,r,z);
            Vector3f normal=polar(a+1.57,w,w*.6f);
            float[] hot=color(j%3==0?light:ink,fade);
            FX.quad(vc,m,polar(a,Math.max(.01f,r-.78f*fade),z*.3f),new Vector3f(p).add(normal),
                    polar(a,r+.23f*fade,z+.13f),p.sub(normal),BLACK,hot,hot,BLACK);
        }
    }

    static void hands(SkillRig.St st,Skill skill,float t,MatrixStack m,VertexConsumerProvider buffers){
        var combo=skill.hands;
        while(!st.trail.isEmpty() && (t-st.trail.peekFirst()[0]>2 || t<st.trail.peekLast()[0]))st.trail.removeFirst();
        for(int i=0;i<combo.clock.count();i++){
            float d=t-combo.clock.hit(i);
            if(d>3 || d<(combo.provoke(i)?-23:-5))continue;
            var arm=combo.right(i)?st.r:st.l;
            Vector3f p=arm.t;
            if(d>=-4 && (st.trail.isEmpty() || t-st.trail.peekLast()[0]>.06f))
                st.trail.addLast(new float[]{t,p.x,p.y,p.z,arm.e.x,arm.e.y,arm.e.z});
            float load=Math.min(1,Math.min(1-d/3,1+d/(combo.provoke(i)?23:5)));
            m.push();
            m.translate(p.x,p.y,p.z);
            var vc=FX.buffer(buffers);
            float r=combo.provoke(i)?8-4*load:3.4f;
            arc(m,vc,t*.63,4.7,r,1.23f,2,skill.color,load);
            arc(m,vc,-t*.59,3.5,r+.51f,.66f,-3,0xe56eff,load);
            if(combo.provoke(i)){
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(62));
                arc(m,vc,t*.37,5.3,r*1.42f,1.52f,-4,0x85cfff,load);
            }
            m.pop();
        }
        if(st.trail.size()>1)SkillFx.ribbon(st.trail,t,skill.color,m,buffers);
    }
}
