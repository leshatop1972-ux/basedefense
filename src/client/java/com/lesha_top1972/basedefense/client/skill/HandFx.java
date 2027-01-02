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
    private record Hit(Skill skill,int i,Vec3d pos,float yaw,int actor,float born){}
    private static final ArrayDeque<Hit> hits=new ArrayDeque<>();
    private static ClientWorld world;
    private record Trace(Vec3d tip,Vec3d base,Vec3d foot,float born){}
    private static final class Path {
        final ArrayDeque<Trace> points=new ArrayDeque<>();
        int ink;
    }
    private static final java.util.Map<Integer,Path> paths=new java.util.HashMap<>();
    private static void changeWorld(ClientWorld next){
        world=next;
        hits.clear();
        paths.clear();
    }

    static void init(){
        ClientPlayNetworking.registerGlobalReceiver(HandStrike.FX,(c,h,b,s)->{
            Skill skill=Skill.byOrdinal(b.readUnsignedByte());
            int i=b.readUnsignedByte();
            Vec3d at=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());
            float yaw=b.readFloat();
            int actor=b.readVarInt();
            c.execute(()->{
                if(c.getNetworkHandler()!=h || c.world==null || skill==null || skill.hands==null
                        || i>=skill.hands.clock.count())return;
                if(world!=c.world)changeWorld(c.world);
                if(hits.size()>=32)hits.removeFirst();
                hits.addLast(new Hit(skill,i,at,yaw,actor,SkillClient.now()));
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(c.world!=world)changeWorld(c.world);
            if(!paths.isEmpty())paths.values().removeIf(p->p.points.isEmpty() || SkillClient.now()-p.points.getLast().born>4);
            while(!hits.isEmpty() && SkillClient.now()-hits.peekFirst().born>=12)hits.removeFirst();
        });
        WorldRenderEvents.AFTER_ENTITIES.register(ctx->{
            if((hits.isEmpty() && paths.isEmpty()) || ctx.consumers()==null || world!=ctx.world())return;
            var m=ctx.matrixStack();
            var vc=FX.buffer(ctx.consumers());
            for(var path:paths.values())drawPath(path,m,vc,ctx.camera().getPos());
            for(var hit:hits){
                Vec3d d=hit.pos.subtract(ctx.camera().getPos());
                float t=SkillClient.now()-hit.born;
                if(d.lengthSquared()>1600 || t<0 || t>=12)continue;
                m.push();
                m.translate(d.x,d.y,d.z);
                // The camera sees most punches side-on. The contact core must
                // stay visible even when the transverse wave is edge-on.
                if(t<3.2f){
                    float size=hit.skill.hands.provoke(hit.i)?1.48f:hit.skill.hands.right(hit.i)?1.03f:.77f;
                    m.push();
                    m.multiply(ctx.camera().getRotation());
                    m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(hit.skill.hands.vulnerability(hit.i)>0?72:hit.i%2==0?13:-21));
                    m.scale(1.52f,.74f,1);
                    float gain=1-t/3.2f;
                    FX.star(vc,m,new Vector3f(0,0,.04f),size*(.63f+.3f*t),gain*gain,1,.89f,.75f);
                    m.pop();
                }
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
    static void recoil(MatrixStack m,int actor,float scale){
        if(scale<=0 || hits.isEmpty())return;
        for(var it=hits.descendingIterator();it.hasNext();){
            var h=it.next();
            float age=SkillClient.now()-h.born;
            if(age>=4)return;
            if(h.actor!=actor || age<0)continue;
            float k=(h.skill.hands.provoke(h.i)?1:h.skill.hands.right(h.i)?.76f:.52f)*scale*MotionStudio.cameraStrength();
            float envelope=k*(1-age/4)*(1-age/4);
            float kick=(float)Math.sin(age*2.9)*envelope;
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(kick*(h.skill.hands.right(h.i)?-1.45f:1.12f)));
            m.scale(1+envelope*.048f,1+envelope*.012f,1);
            return;
        }
    }

    // A tapered shard in the vertical plane of travel. Its tip leads,
    // the hot internal edge dies before the outer silhouette.
    private static void shard(MatrixStack m,VertexConsumer vc,Vector3f p,Vector3f q,
                              float w,int ink,int light,float gain){
        var mid=new Vector3f(p).lerp(q,.69f);
        var n=new Vector3f(w*.38f,(q.z-p.z)*w,(p.y-q.y)*w);
        var a=new Vector3f(mid).add(n);
        var b=new Vector3f(mid).fma(-.66f,n);
        FX.quad(vc,m,p,a,q,b,BLACK,color(ink,gain),color(light,gain*.45f),color(ink,gain*.54f));
        FX.quad(vc,m,p,a,q,mid,BLACK,color(light,gain*.4f),BLACK,color(light,gain));
    }

    private static void discharge(MatrixStack m,VertexConsumer vc,Hit h,float t,int ink,int light){
        boolean echo=h.skill.hands.provoke(h.i),rise=h.skill.hands.vulnerability(h.i)>0;
        float life=echo?12:rise?10:8;
        if(t>=life)return;
        float u=t/life,fade=1-u;
        float reach=1-fade*fade*fade;
        // Forward cone, bent upward by the uppercut. Tips are staggered in
        // depth, so the cone has volume when seen from either shoulder.
        m.push();
        if(rise)m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-61));
        else if(hookAngle(h)!=0)m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(hookAngle(h)));
        int count=echo?17:10;
        for(int j=0;j<count;j++){
            double angle=j*2.39996+h.i*.9;
            float r=(.28f+.115f*(j%6))*reach;
            float z=(.9f+.28f*(j%5))*reach;
            var tip=polar(angle,r,z);
            var base=polar(angle-.21,r*u,z*u-.26f*fade);
            shard(m,vc,base,tip,(j%3==0?.205f:.065f)*fade,ink,light,fade);
        }
        // The middle blows have their own silhouette between the opening
        // jab and the large release. A fork opens along the axis of travel.
        if(h.skill==Skill.FOURTH_ECHO && !echo && t<5){
            float power=1-t/5;
            for(int side:new int[]{-1,1}){
                float lift=side*(h.i==1?.87f:h.i==0?.54f:.36f);
                float length=h.i==2?2.33f:1.47f;
                var start=new Vector3f(0,0,-.37f*power);
                var end=new Vector3f(.16f*side,lift*reach,length*reach);
                shard(m,vc,start,end,.17f*power,0x3878ff,0xb9faff,power);
            }
        }
        if(echo || rise){
            m.translate(0,0,reach*1.26);
            arc(m,vc,1.2+reach*3,4.7,.16f+.76f*reach,.16f*fade,.31f,ink,fade);
            arc(m,vc,3.4-reach,3.1,.2f+.76f*reach,.05f*fade,.26f,light,fade);
        }
        m.pop();
        // Delayed peeling crescent. The red pair cuts opposite diagonals.
        if(t>.65f && (rise || h.skill==Skill.FAULT_BEAT)){
            m.push();
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-76));
            if(rise)m.translate(.64,.16,0);
            double a=(rise?-.6:h.i==0?-3.6:.3)+reach*(rise?2.1:1.22);
            float r=.5f+reach*.83f;
            arc(m,vc,a,3.2,r,.24f*fade,.21f,ink,fade);
            arc(m,vc,a+.25,2.65,r+.09f,.06f*fade,.21f,light,fade);
            m.pop();
        }
    }
    private static float hookAngle(Hit h){
        return h.skill.hands.right(h.i) && !h.skill.hands.provoke(h.i)?-27:0;
    }
    private static void impact(MatrixStack m,VertexConsumer vc,Hit h,float t){
        boolean echo=h.skill.hands.provoke(h.i),rise=h.skill.hands.vulnerability(h.i)>0;
        boolean hook=h.skill.hands.right(h.i);
        float fade=1-t/12, spread=1-fade*fade*fade;
        float size=echo?1.62f:hook?1.19f:1.02f;
        m.scale(size,size,size);
        int ink=h.skill.color,light=echo?0xff85fa:rise?0xefbcff:h.skill==Skill.FOURTH_ECHO?0xa1faff:0xffbf88;
        discharge(m,vc,h,t,ink,light);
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
        int count=echo?21:11;
        for(int j=0;j<count;j++){
            double a=j*2.4+h.i*.82;
            float r=.08f+spread*(.58f+.19f*(j%5)),z=spread*((j%4)*.28f-.31f);
            float w=(j%3==0?.14f:.048f)*fade;
            Vector3f p=polar(a,r,z);
            Vector3f normal=polar(a+1.57,w,w*.6f);
            float[] hot=color(j%3==0?light:ink,fade);
            float fall=.007f*t*t;
            p.y-=fall;
            var tail=polar(a,Math.max(.01f,r-.78f*fade),z*.3f);
            var tip=polar(a,r+.23f*fade,z+.13f);
            tail.y-=fall*.88f;
            tip.y-=fall*1.06f;
            FX.quad(vc,m,tail,new Vector3f(p).add(normal),tip,p.sub(normal),BLACK,hot,hot,BLACK);
        }
    }

    private static Vector3f relative(Vec3d p,Vec3d camera){
        return new Vector3f((float)(p.x-camera.x),(float)(p.y-camera.y),(float)(p.z-camera.z));
    }
    private static void drawPath(Path path,MatrixStack m,VertexConsumer vc,Vec3d camera){
        float now=SkillClient.now();
        Trace last=null;
        for(var point:path.points){
            if(now-point.born>3.2f || point.tip.squaredDistanceTo(camera)>1600)continue;
            if(last!=null){
                float a=Math.max(0,1-(now-last.born)/3.2f),b=Math.max(0,1-(now-point.born)/3.2f);
                var p=relative(last.tip,camera);
                var q=relative(point.tip,camera);
                var r=relative(point.base,camera);
                var s=relative(last.base,camera);
                FX.quad(vc,m,p,q,r,s,color(path.ink,a*a*.8f),color(path.ink,b*b*.8f),BLACK,BLACK);
                FX.quad(vc,m,p,q,new Vector3f(q).lerp(r,.14f),new Vector3f(p).lerp(s,.14f),
                        color(0xffddff,a*.72f),color(0xffddff,b*.72f),BLACK,BLACK);
                if(last.foot.squaredDistanceTo(point.foot)>.0001){
                    var l=relative(last.foot,camera);
                    var n=relative(point.foot,camera);
                    for(int side:new int[]{-1,1}){
                        var offset=new Vector3f(n).sub(l);
                        offset.set(offset.z,0,-offset.x);
                        if(offset.lengthSquared()<1e-7f)continue;
                        offset.normalize(.28f*side);
                        var start=new Vector3f(l).add(offset);
                        var end=new Vector3f(n).add(offset);
                        FX.quad(vc,m,start,end,new Vector3f(end).add(0,.17f*b,0),new Vector3f(start).add(0,.17f*a,0),
                                color(path.ink,a*.58f),color(path.ink,b*.58f),BLACK,BLACK);
                    }
                }
            }
            last=point;
        }
    }
    private static Vec3d point(Vec3d foot,float yaw,Vector3f v){
        return foot.add(new Vec3d(v.x/16,1.5-v.y/16,-v.z/16).rotateY(-yaw));
    }
    private static void trace(net.minecraft.client.network.AbstractClientPlayerEntity pl,float delta,
                              BlockyArm.Sol arm,Skill skill){
        if(world!=pl.getWorld() || (!paths.containsKey(pl.getId()) && paths.size()>=32))return;
        var path=paths.computeIfAbsent(pl.getId(),id->new Path());
        float now=SkillClient.now();
        var foot=pl.getLerpedPos(delta);
        float yaw=(float)Math.toRadians(net.minecraft.util.math.MathHelper.lerpAngleDegrees(delta,pl.prevHeadYaw,pl.headYaw));
        var tip=point(foot,yaw,arm.t);
        var base=point(foot,yaw,arm.e);
        while(!path.points.isEmpty() && now-path.points.getFirst().born>3.2f)path.points.removeFirst();
        var last=path.points.peekLast();
        if(last!=null){
            if(now<last.born || last.tip.squaredDistanceTo(tip)>6.25 || now-last.born>1.6f || path.ink!=skill.color)
                path.points.clear();
            else if(now-last.born<.095f)return;
        }
        path.ink=skill.color;
        path.points.addLast(new Trace(tip,base,foot.add(0,.045,0),now));
    }
    static void hands(net.minecraft.client.network.AbstractClientPlayerEntity pl,float delta,SkillRig.St st,Skill skill,float t,MatrixStack m,VertexConsumerProvider buffers){
        var combo=skill.hands;
        for(int i=0;i<combo.clock.count();i++){
            float d=t-combo.clock.hit(i);
            if(d>3 || d<(combo.provoke(i)?-23:-5))continue;
            var arm=combo.right(i)?st.r:st.l;
            Vector3f p=arm.t;
            if(d>=-4 && d<=2.6f)trace(pl,delta,arm,skill);
            float load=Math.min(1,Math.min(1-d/3,1+d/(combo.provoke(i)?23:5)));
            m.push();
            m.translate(p.x,p.y,p.z);
            var vc=FX.buffer(buffers);
            float r=combo.provoke(i)?9-5*load:3.4f;
            if(combo.provoke(i) && d<0){
                for(int j=0;j<11;j++){
                    float u=(t*.14f+j*.38197f)%1;
                    double angle=j*2.4+t*.17;
                    float radius=(1-u)*14+2;
                    shard(m,vc,polar(angle,radius+2,6-6*u),polar(angle+.19,radius,4-6*u),
                            .25f,skill.color,0xbbeaff,load*4*u*(1-u));
                }
            }
            arc(m,vc,t*.63,4.7,r,1.23f,2,skill.color,load);
            arc(m,vc,-t*.59,3.5,r+.51f,.66f,-3,0xe56eff,load);
            if(combo.provoke(i)){
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(62));
                arc(m,vc,t*.37,5.3,r*1.42f,1.52f,-4,0x85cfff,load);
            }
            m.pop();
        }

    }
}
