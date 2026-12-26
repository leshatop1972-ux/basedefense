package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.skill.Skills;
import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.client.weapon.fp.FpFx;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import java.util.ArrayDeque;

/** Marks the actual path left in the world, independent of the local arm animation. */
public final class CounterFx {
    private static final FpFx FX = new FpFx(new Identifier(Basedefense.MOD_ID,"textures/fx/skill_white.png"),.5f,.5f);
    private record Mark(Vec3d from, Vec3d to, float born, boolean forward, float height, int tint) {}
    private static final ArrayDeque<Mark> marks = new ArrayDeque<>();
    private static ClientWorld world;
    private static Vec3d lag=Vec3d.ZERO;
    private static float launch=-100, speed;
    private CounterFx() {}

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(Skills.S2C_STEP,(client,handler,buf,sender)->{
            int id=buf.readVarInt();
            boolean forward=buf.readBoolean();
            Vec3d from=new Vec3d(buf.readDouble(),buf.readDouble(),buf.readDouble());
            Vec3d to=new Vec3d(buf.readDouble(),buf.readDouble(),buf.readDouble());
            client.execute(()->{
                if (client.getNetworkHandler()!=handler || client.world==null) return;
                add(client.world,new Mark(from,to,SkillClient.now(),forward,0,forward?0xff6034:0xe7ab77));
                if (client.player!=null && client.player.getId()==id) {
                    launch=SkillClient.now();
                    lag=from.subtract(to).multiply(forward?.48:.32);
                    speed=(forward?1:-.38f)*Math.min(1,(float)from.distanceTo(to)/2);
                }
            });
        });
        WorldRenderEvents.AFTER_ENTITIES.register(CounterFx::render);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client->{
            if (client.world!=world) reset(client.world);
            marks.removeIf(m->SkillClient.now()-m.born>12);
        });
    }

    private static void reset(ClientWorld w) {
        marks.clear();
        world=w;
        launch=-100;
    }

    private static void add(ClientWorld w, Mark mark) {
        if (world!=w) reset(w);
        if (marks.size()>=48) marks.removeFirst();
        marks.addLast(mark);
    }

    static void burst(ClientWorld w, Vec3d p, float height, int burn) {
        add(w,new Mark(p,p,SkillClient.now(),false,Math.max(.4f,height),burn>0?0xff6420:0xffb320));
    }

    /** The camera catches up over the two frames of the lunge. Never push it into a wall. */
    public static Vec3d follow(Vec3d position, boolean thirdPerson) {
        float t=(SkillClient.now()-launch)/2.25f;
        if (t<0 || t>=1 || world==null || world!=MinecraftClient.getInstance().world) return position;
        Vec3d offset=lag.multiply((thirdPerson?1:.65)*MotionStudio.cameraStrength()*(1-t)*(1-t));
        int steps=(int)Math.ceil(offset.length()/.08);
        Vec3d last=position;
        for (int i=1;i<=steps;i++) {
            Vec3d sample=position.add(offset.multiply((double)i/steps));
            if (!world.isSpaceEmpty(null,net.minecraft.util.math.Box.of(sample,.28,.28,.28))) break;
            last=sample;
        }
        return last;
    }

    public static float fov() {
        var mc=MinecraftClient.getInstance();
        if (mc.player==null || mc.world!=world || mc.getCameraEntity()!=mc.player) return 0;
        float t=(SkillClient.now()-launch)/4.5f;
        return t<0 || t>=1 ? 0 : speed*8*(1-t)*(1-t)*MotionStudio.cameraStrength();
    }

    private static void render(WorldRenderContext ctx) {
        if (marks.isEmpty() || ctx.consumers()==null || world!=ctx.world()) return;
        var m=ctx.matrixStack();
        Vec3d camera=ctx.camera().getPos();
        float now=SkillClient.now();
        for (Mark mark:marks) {
            float age=now-mark.born;
            if (age<0 || age>=(mark.height>0?12:5)) continue;
            Vec3d origin=mark.from.subtract(camera);
            if (origin.lengthSquared()>48*48) continue;
            m.push();
            m.translate(origin.x,origin.y,origin.z);
            if (mark.height>0) burst(ctx,m,mark,age);
            else streaks(FX.buffer(ctx.consumers()),m,mark,age);
            m.pop();
        }
    }

    private static void streaks(VertexConsumer vc, MatrixStack m, Mark mark, float age) {
        Vec3d d=mark.to.subtract(mark.from);
        Vec3d side=new Vec3d(-d.z,0,d.x).normalize();
        float k=1-age/5;
        for(int i=0;i<8;i++) {
            double offset=(i%2==0?1:-1)*(.23+.055*(i%4));
            Vec3d base=side.multiply(offset).add(0,.13+i*.16,0);
            Vec3d a=base.add(d.multiply(.04*(i%4)+age*.09));
            Vec3d b=base.add(d.multiply(.91-.075*(i%3))).add(0,.09,0);
            float power=k*k*(mark.forward?.78f:.35f);
            stroke(vc,m,a,b,new Vec3d(0,(i%3==0?.058:.023)*k,0),mark.tint,power);
        }
    }

    private static void burst(WorldRenderContext ctx, MatrixStack m, Mark mark, float age) {
        float t=age/12, k=1-t;
        var vc=FX.buffer(ctx.consumers());
        // Broken compression fronts, the second one delayed and tighter.
        for(int wave=0;wave<2;wave++) {
            float u=(age-3*wave)/9;
            if(u<0 || u>=1) continue;
            double radius=(.25+1.25*(1-(1-u)*(1-u)))*(1-.29*wave);
            for(int i=0;i<36;i++) {
                if ((i+wave)%6==0) continue;
                double a=i*Math.PI/18, b=a+Math.PI/18;
                double y=.06+wave*.14;
                stroke(vc,m,new Vec3d(Math.cos(a)*radius,y,Math.sin(a)*radius),
                        new Vec3d(Math.cos(b)*radius,y,Math.sin(b)*radius),
                        new Vec3d(0,.055*(1-u),0),mark.tint,.85f*(1-u));
            }
        }
        m.translate(0,mark.height*.59,0);
        m.multiply(ctx.camera().getRotation());
        // Leave the middle open so the target remains visible.
        for(int side:new int[]{-1,1}) {
            for(int i=0;i<6;i++) {
                double a=(i-2.5)*.44+.045*(i%2);
                Vec3d dir=new Vec3d(side*Math.cos(a),Math.sin(a),0);
                double r=.22+t*(.64+.08*i);
                stroke(vc,m,dir.multiply(r),dir.multiply(r+k*(i%2==0?.66:.35)),
                        new Vec3d(-dir.y*.055*k,dir.x*.055*k,0),i%2==0?mark.tint:0xffdf8c,k);
            }
        }
        if (age<10 && !MinecraftClient.getInstance().options.hudHidden) {
            m.translate(.64,mark.height*.34+t*.36,.04);
            float size=.34f*Math.min(1,(10-age)/3);
            m.scale(-size,-size,size);
            EffectBillboard.symbol(m,ctx.consumers(),0,-.5f,-.5f,1);
            var tr=MinecraftClient.getInstance().textRenderer;
            m.translate(.46,-.19,.01);
            m.scale(.052f,.052f,.052f);
            tr.draw("ТРЕМОР",0,0,0xffffc557,false,m.peek().getPositionMatrix(),ctx.consumers(),
                    net.minecraft.client.font.TextRenderer.TextLayerType.NORMAL,0xe7221110,0xf000f0);
        }
    }

    private static void stroke(VertexConsumer vc,MatrixStack m,Vec3d a,Vec3d b,Vec3d half,int rgb,float power) {
        Vector3f tail=a.toVector3f(), tip=b.toVector3f();
        Vector3f l=a.lerp(b,.35).add(half).toVector3f(), r=a.lerp(b,.35).subtract(half).toVector3f();
        float[] dark={0,0,0}, hot={power*((rgb>>16)&255)/255f,power*((rgb>>8)&255)/255f,power*(rgb&255)/255f};
        FX.quad(vc,m,tail,l,tip,r,dark,hot,dark,hot);
        FX.quad(vc,m,tail,r,tip,l,dark,hot,dark,hot);
    }
}
