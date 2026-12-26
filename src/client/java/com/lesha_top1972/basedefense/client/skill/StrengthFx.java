package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.client.weapon.fp.FpFx;
import com.lesha_top1972.basedefense.skill.StrengthTest;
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
    private static final float[] TILT={.76f,-.64f,.13f,0,-1.19f};
    private static final float[] BLACK={0,0,0};
    private StrengthFx() {}
    private static Vec3d point(PacketByteBuf b) { return new Vec3d(b.readDouble(),b.readDouble(),b.readDouble()); }

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(StrengthTest.FX,(client,handler,b,sender)->{
            int stage=b.readInt();
            boolean full=b.readBoolean();
            Vec3d from=point(b),to=point(b);
            client.execute(()->{
                if (client.world==null || stage< -1 || stage>9) return;
                if (world!=client.world) { marks.clear(); world=client.world; }
                if (marks.size()>=48) marks.removeFirst();
                marks.add(new Mark(from,to,stage,full,SkillClient.now()));
            });
        });
        WorldRenderEvents.AFTER_ENTITIES.register(StrengthFx::draw);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h,c)->{
            marks.clear(); world=null;
        });
    }

    private static void draw(WorldRenderContext ctx) {
        if (ctx.consumers()==null || world!=ctx.world() || marks.isEmpty()) return;
        float now=SkillClient.now();
        marks.removeIf(k->now-k.born>10);
        Vec3d camera=ctx.camera().getPos();
        MatrixStack m=ctx.matrixStack();
        for (Mark k:marks) {
            float u=(now-k.born)/(k.stage<5?5:k.stage==9?10:7);
            if (u<0 || u>=1 || camera.squaredDistanceTo(k.b)>2304) continue;
            Vec3d d=k.b.subtract(k.a);
            if (d.horizontalLengthSquared()<.001) continue;
            Vector3f dir=new Vector3f((float)d.x,0,(float)d.z).normalize();
            Vector3f side=new Vector3f(-dir.z,0,dir.x);
            Vec3d o=k.b.subtract(camera);
            m.push();
            m.translate(o.x,o.y,o.z);
            VertexConsumer vc=BRUSH.buffer(ctx.consumers());
            float fade=(1-u)*(1-u);
            if (k.stage<5) {
                // Tapered parallel wakes. Middle empty so the camera can travel between them.
                for (int j=-2;j<=2;j++) {
                    Vector3f end=new Vector3f(side).mul((j<0?-1:1)*(.33f+.08f*Math.abs(j)));
                    end.y=j*.24f;
                    Vector3f start=new Vector3f(end).fma((float)(u-1)*(.98f-.12f*Math.abs(j)),d.toVector3f());
                    start.y-=.18f;
                    streak(vc,m,start,end,new Vector3f(0,1,0),.047f,fade*(k.stage<0?.35f:.9f),k.full);
                }
            } else {
                int n=k.stage-5;
                Vector3f cut=side.mul((float)Math.cos(TILT[n]),new Vector3f());
                cut.y=(float)Math.sin(TILT[n]);
                Vector3f normal=new Vector3f(dir).cross(cut);
                float size=(n==0?2.55f:n==4?2.2f:1.52f)*(.86f+.35f*u);
                if (n==3) {
                    for (int j=0;j<6;j++) {
                        float a=j*1.0472f;
                        Vector3f radial=new Vector3f(side).mul((float)Math.cos(a));
                        radial.y=(float)Math.sin(a);
                        Vector3f start=new Vector3f(radial).mul(.23f).fma(-.68f,dir);
                        Vector3f end=new Vector3f(radial).mul(.4f+u).fma(1.6f+u,dir);
                        streak(vc,m,start,end,radial,.095f,fade,k.full);
                    }
                } else {
                    for (int j=0;j<3;j++) {
                        Vector3f prev=null;
                        for (int i=0;i<=18;i++) {
                            float v=i/9f-1;
                            Vector3f p=new Vector3f(cut).mul(v*size*(1-.135f*j))
                                    .fma(.22f-.83f*v*v+.31f*u,dir).fma((j-1)*(.17f+.18f*u),normal);
                            if (prev!=null) {
                                float w=(1-v*v)*fade*(j==1?1:.5f);
                                Vector3f off=new Vector3f(normal).mul(w*(n==4?.26f:.17f));
                                float[] red={w,.018f*w,.055f*w};
                                BRUSH.quad(vc,m,new Vector3f(prev).sub(off),prev,p,new Vector3f(p).sub(off),
                                        BLACK,red,red,BLACK);
                                off.mul(-.26f);
                                float[] core={w,w*(k.full?.59f:.22f),.13f*w};
                                BRUSH.quad(vc,m,prev,new Vector3f(prev).sub(off),new Vector3f(p).sub(off),p,
                                        core,BLACK,BLACK,core);
                            }
                            prev=p;
                        }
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

    private static void streak(VertexConsumer vc,MatrixStack m,Vector3f a,Vector3f b,Vector3f across,
                               float width,float k,boolean full) {
        Vector3f mid=new Vector3f(a).lerp(b,.64f);
        float[] hot={k,k*(full?.51f:.13f),k*.064f};
        BRUSH.quad(vc,m,a,new Vector3f(mid).fma(width,across),b,new Vector3f(mid).fma(-width,across),
                BLACK,hot,BLACK,hot);
    }
}
