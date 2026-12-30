package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.client.weapon.fp.FpFx;
import com.lesha_top1972.basedefense.skill.StrengthTest;
import com.lesha_top1972.basedefense.skill.SeveranceSequence;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import java.util.ArrayDeque;

/** Strips stay at the server-confirmed blade crossing, even as the wielder changes sides. */
final class StrengthFx {
    private static final FpFx BRUSH=new FpFx(new Identifier(Basedefense.MOD_ID,"textures/fx/skill_white.png"),.5f,.5f);
    private static final ArrayDeque<Mark> marks=new ArrayDeque<>();
    private static ClientWorld world;
    private record Mark(Vec3d a,Vec3d b,int stage,boolean full,float born) {}
    private static final float[] TILT={-.72f,-.93f,.12f,0,-1.24f};
    private static final float[] BLACK={0,0,0};
    private StrengthFx() {}
    private static Vec3d point(PacketByteBuf b) { return new Vec3d(b.readDouble(),b.readDouble(),b.readDouble()); }

    private record Step(ClientWorld world,int actor,Vec3d end,float yaw,float pitch) {}
    private static final ArrayDeque<Step> steps=new ArrayDeque<>();

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(StrengthTest.STRIDE,(client,handler,b,sender)->{
            int actor=b.readInt();
            Vec3d end=point(b);
            float yaw=b.readFloat(),pitch=b.readFloat();
            client.execute(()->{
                if (client.getNetworkHandler()!=handler || client.world==null) return;
                if (steps.size()>=8) steps.removeFirst();
                steps.addLast(new Step(client.world,actor,end,yaw,pitch));
            });
        });
        // Apply after vanilla snapshots the previous transform, so every rendered frame interpolates.
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client->{
            Step s=steps.pollFirst();
            // Do not collapse several updates arriving in the same frame into a single jump.
            // Bound latency under a long stall, without skipping the entire stride.
            if (steps.size()>3) s=steps.removeFirst();
            var p=client.player;
            if (s==null || p==null || s.world!=client.world || p.getId()!=s.actor || !p.isAlive()) return;
            boolean slice=SkillClient.sliceAge(p.getId())>=0;
            double limit=(slice || SkillClient.stormAge(p.getId())>=0)?SeveranceSequence.MAX_PASS+.1:8;
            if (p.squaredDistanceTo(s.end)>limit*limit || SkillClient.cinematicAge(p.getId())<0) {
                steps.clear();
                return;
            }
            p.setPosition(s.end);
            p.setYaw(p.getYaw()+net.minecraft.util.math.MathHelper.wrapDegrees(s.yaw-p.getYaw()));
            if(slice || SkillClient.stormAge(p.getId())>=0) {
                SkillView.cutYaw=s.yaw;
                p.setHeadYaw(p.getYaw());
            }
            p.setPitch(s.pitch);
        });
        ClientPlayNetworking.registerGlobalReceiver(StrengthTest.FX,(client,handler,b,sender)->{
            int stage=b.readInt();
            boolean full=b.readBoolean();
            Vec3d from=point(b),to=point(b);
            client.execute(()->{
                if (client.getNetworkHandler()!=handler || client.world==null || stage< -1 || stage>9) return;
                if (world!=client.world) { marks.clear(); world=client.world; }
                if (marks.size()>=48) marks.removeFirst();
                marks.add(new Mark(from,to,stage,full,SkillClient.now()));
                if (stage>=5 && client.player!=null && client.player.squaredDistanceTo(to)<32*32) {
                    // Short-lived embers continue along the impact even after a kill releases the pose.
                    int count=stage==9?59:stage==5?37:21;
                    for (int j=0;j<count;j++) {
                        double a=j*2.39996, speed=.08+.035*(j%6);
                        var type=j%7==0?net.minecraft.particle.ParticleTypes.FLAME:j%3==0?net.minecraft.particle.ParticleTypes.SMOKE:
                                net.minecraft.particle.ParticleTypes.SMALL_FLAME;
                        world.addParticle(type,to.x,to.y-(stage==9?.65:0),to.z,
                                Math.sin(a)*speed,(stage==9?.28:.07)+.035*(j%7),Math.cos(a)*speed);
                    }
                }
            });
        });
        WorldRenderEvents.AFTER_ENTITIES.register(StrengthFx::draw);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h,c)->{
            steps.clear(); marks.clear(); world=null;
        });
    }

    static int lifetime(int stage){return stage<5?5:stage==9?15:9;}

    private static void draw(WorldRenderContext ctx) {
        if (ctx.consumers()==null || world!=ctx.world() || marks.isEmpty()) return;
        float now=SkillClient.now();
        marks.removeIf(k->now-k.born>=lifetime(k.stage));
        Vec3d camera=ctx.camera().getPos();
        MatrixStack m=ctx.matrixStack();
        for (Mark k:marks) {
            float age=now-k.born;
            float u=age/lifetime(k.stage);
            if (u<0 || u>=1 || camera.squaredDistanceTo(k.b)>2304) continue;
            Vec3d d=k.b.subtract(k.a);
            if (d.horizontalLengthSquared()<.001) continue;
            Vector3f dir=new Vector3f((float)d.x,0,(float)d.z).normalize();
            Vector3f side=new Vector3f(-dir.z,0,dir.x);
            Vec3d o=k.b.subtract(camera);
            m.push();
            m.translate(o.x,o.y,o.z);
            if (k.stage>=5) {
                int strike=k.stage-5;
                // Put the local impact origin (0,0,1.72) under the actual victim.
                // The attacker's floor is encoded by the start point, one block above it.
                m.push();
                m.translate(0,k.a.y-1-k.b.y,0);
                m.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotation((float)Math.atan2(dir.x,dir.z)));
                m.translate(0,0,-1.72);
                TigerSweep.impact(strike,age,m,ctx.consumers());
                m.pop();
                brush(ctx,m,dir,side,strike,u,k.full);
            }
            VertexConsumer vc=BRUSH.buffer(ctx.consumers());
            float fade=(1-u)*(1-u);
            if (k.stage<5) {
                // Tapered parallel wakes. Middle empty so the camera can travel between them.
                for (int j=-2;j<=2;j++) {
                    Vector3f end=new Vector3f(side).mul((j<0?-1:1)*(.33f+.08f*Math.abs(j)));
                    end.y=j*.29f;
                    Vector3f start=new Vector3f(end).fma((float)(u-1)*(1.25f-.12f*Math.abs(j)),d.toVector3f());
                    start.y-=.18f;
                    streak(vc,m,start,end,new Vector3f(0,1,0),.047f,fade*(k.stage<0?.35f:.9f),k.full);
                }
            } else {
                int n=k.stage-5;
                if (n==4) {
                    // Carry the rising edge past the target during follow-through.
                    float rise=Math.min(1,u*4);
                    for(int j=-5;j<=5;j++) {
                        float x=j*.19f;
                        Vector3f root=new Vector3f(side).mul(x);
                        root.y=-.86f;
                        Vector3f tip=new Vector3f(root).fma(x*(.65f+u)+.42f,side).fma(.13f*(j%3),dir);
                        tip.y+=rise*(4.6f-.56f*Math.abs(j)+.32f*(float)Math.sin(7*j));
                        streak(vc,m,root,tip,side,.12f*(1-u),fade,true);
                    }
                }
                if (n==3) {
                    for (int j=0;j<6;j++) {
                        float a=j*1.0472f;
                        Vector3f radial=new Vector3f(side).mul((float)Math.cos(a));
                        radial.y=(float)Math.sin(a);
                        Vector3f start=new Vector3f(radial).mul(.23f).fma(-.68f,dir);
                        Vector3f end=new Vector3f(radial).mul(.4f+u).fma(1.6f+u,dir);
                        streak(vc,m,start,end,radial,.095f,fade,k.full);
                    }
                }
                for(int j=0;j<(n==4?15:8);j++) {
                    float a=2.4f*j+n;
                    Vector3f ray=new Vector3f(side).mul((float)Math.cos(a));
                    ray.y=(float)Math.sin(a);
                    ray.fma(.37f*(j%3-1),dir);
                    float r=(.25f+u)*(1.15f+.26f*(j%4))*(n==4?1.45f:1);
                    streak(vc,m,new Vector3f(ray).mul(.46f*r),new Vector3f(ray).mul(r),
                            new Vector3f(dir).cross(ray),.038f,fade,k.full);
                }
            }
            m.pop();
        }
    }

    // Each layer gets its own buffer pass. Switching layers invalidates the previous consumer.
    private static void brush(WorldRenderContext ctx,MatrixStack m,Vector3f dir,Vector3f side,int n,float age,boolean full) {
        float radius=switch(n) {case 0->3.15f;case 3->2.7f;case 4->3.6f;default->2.32f;};
        float thickness=n==4?.67f:n==0?.54f:n==3?.24f:.36f;
        float angle=TILT[n];
        Vector3f along=new Vector3f(side).mul((float)Math.cos(angle));
        along.y=(float)Math.sin(angle);
        Vector3f across=new Vector3f(dir).cross(along);
        if(n==3) {along.set(dir);across.set(0,1,0);}
        float fade=1-age*age;
        float sign=n==1?1:-1;
        float sweep=Math.min(1,.62f+age*2.3f);
        for(int layer=0;layer<2;layer++) {
            VertexConsumer out=layer==0?BRUSH.translucent(ctx.consumers()):BRUSH.buffer(ctx.consumers());
            float[] ink={.055f,.002f,.017f,.82f*fade};
            float[] wine={.49f,.006f,.03f,.72f*fade};
            float[] red={.94f*fade,.018f*fade,.043f*fade};
            float[] gold={fade,(full?.79f:.54f)*fade,.17f*fade};
            Vector3f last=null,edge=null,outer=null;
            for(int j=0;j<=32;j++) {
                float v=sign*(j*sweep/16-1);
                float taper=(float)Math.sin(Math.PI*j/32);
                float tooth=(float)Math.sin(j*13.7+n)*.16f+(j%5==1?.53f:0);
                float curve=n==0?.77f:n==1?-.58f:n==2?.34f:n==3?0:-.28f;
                Vector3f p=new Vector3f(along).mul(v*radius*(.92f+.19f*age))
                        .fma(.06f-.64f*v*v+.28f*age-.035f*layer,dir)
                        .fma(curve*(.24f-v*v)+tooth*.055f*taper,across);
                float w=taper*thickness*(1-.72f*age);
                Vector3f rim=new Vector3f(p).fma(w*(layer==0?.45f:.125f),across);
                Vector3f back=new Vector3f(p).fma(-w*(layer==0?1.28f+tooth:.86f+tooth*.7f),across);
                if(last!=null) {
                    if(layer==0) BRUSH.quadA(out,m,outer,edge,rim,back,ink,wine,wine,ink);
                    else {
                        BRUSH.quad(out,m,outer,last,p,back,BLACK,red,red,BLACK);
                        BRUSH.quad(out,m,last,edge,rim,p,gold,red,red,gold);
                        if(j%4==2) {
                            Vector3f tip=new Vector3f(back).fma(-w*(1.1f+age),across).fma(-sign*.36f,along);
                            streak(out,m,last,tip,along,w*.16f,fade,false);
                        }
                    }
                }
                last=p; edge=rim; outer=back;
            }
        }
    }

    private static void streak(VertexConsumer vc,MatrixStack m,Vector3f a,Vector3f b,Vector3f across,
                               float width,float k,boolean full) {
        Vector3f mid=new Vector3f(a).lerp(b,.64f);
        float[] hot={k,k*(full?.51f:.13f),k*.064f};
        BRUSH.quad(vc,m,a,new Vector3f(mid).fma(width,across),b,new Vector3f(mid).fma(-width,across),
                BLACK,hot,BLACK,hot);
    }
}
