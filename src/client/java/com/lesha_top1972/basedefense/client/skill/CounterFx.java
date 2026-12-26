package com.lesha_top1972.basedefense.client.skill;

import com.lesha_top1972.basedefense.skill.Skills;
import com.lesha_top1972.basedefense.skill.Skill;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.RotationAxis;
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
    private static final Identifier WHITE = new Identifier(Basedefense.MOD_ID,"textures/fx/skill_white.png");
    private static final FpFx FX = new FpFx(WHITE,.5f,.5f);
    private static final int BURST_TICKS=16;
    private static final float[] FAULT={0,.04f,-.09f,.37f,-.26f,.12f,-.065f,.025f,0};
    private static final float[] INK={.21f,.085f,.045f};
    private static final float[] GOLD={1,.71f,.16f};
    private static final float[] EMBER={1,.36f,.065f};
    private static final float[] CORE={1,.94f,.65f};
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
            marks.removeIf(m->SkillClient.now()-m.born>=(m.height>0?BURST_TICKS:5));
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
        Vec3d offset=lag.multiply((thirdPerson?1:.94)*MotionStudio.cameraStrength()*(1-t)*(1-t));
        int steps=(int)Math.ceil(offset.length()/.08);
        Vec3d last=position;
        for (int i=1;i<=steps;i++) {
            Vec3d sample=position.add(offset.multiply((double)i/steps));
            if (!world.isSpaceEmpty(null,net.minecraft.util.math.Box.of(sample,.28,.28,.28))) break;
            last=sample;
        }
        return last;
    }

    private static final Motion.Track LOAD = new Motion.Track(0,0, 7,0, 14,-4, 16,0);
    private static final Motion.Track ROLL = new Motion.Track(0,0, 2,-1.2f, 8,1.6f,
            14.4f,4.1f, 17,-2.6f, 19,-3.4f, 24,.65f, 30,0);

    private static boolean localCounter(MinecraftClient mc) {
        return mc.player!=null && mc.getCameraEntity()==mc.player && mc.options.getPerspective().isFirstPerson()
                && SkillClient.skillOf(mc.player.getId())==Skill.BLOCK_TREMOR.ordinal();
    }

    public static void bank(MatrixStack matrices) {
        var mc=MinecraftClient.getInstance();
        if (!localCounter(mc)) return;
        int id=mc.player.getId();
        float roll=ROLL.at(SkillClient.counterTime(id))-1.15f*SkillClient.impact(id);
        if (roll!=0) matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(
                roll*SkillClient.weight(id)*MotionStudio.cameraStrength()));
    }

    public static float fov() {
        var mc=MinecraftClient.getInstance();
        if (mc.player==null || mc.world!=world || mc.getCameraEntity()!=mc.player) return 0;
        float t=(SkillClient.now()-launch)/4.5f;
        float boost=t<0 || t>=1 ? 0 : speed*8*(1-t)*(1-t);
        if (localCounter(mc)) {
            int id=mc.player.getId();
            boost+=(LOAD.at(SkillClient.counterTime(id))-3*SkillClient.impact(id))*SkillClient.weight(id);
        }
        return boost*MotionStudio.cameraStrength();
    }

    // The world trail is behind the eyes. Carry its near edge past the
    // player in hand space, only when a step actually happened.
    static void firstPerson(MatrixStack m, VertexConsumerProvider buffers,
                            Vector3f fist, float age, float weight) {
        float u=(SkillClient.now()-launch)/3.6f;
        if (world==MinecraftClient.getInstance().world && u>=0 && u<1 && speed!=0) {
            var vc=FX.buffer(buffers);
            float scale=Math.abs(speed)*weight*(1-u)*MotionStudio.cameraStrength();
            for (int i=0;i<8;i++) {
                int side=i%2==0?1:-1;
                double y=(i/2-1.5)*.166+.034*side;
                Vec3d p=new Vec3d(side*(.48+.032*(i%3)),y,-.68);
                double phase=speed>0?u:1-u;
                stroke(vc,m,p.add(p.x*.42*phase,y*.42*phase,0),
                        p.add(side*(.28+.21*phase),y*.53,.105),
                        new Vec3d(0,.006*(1-u),0),i%3==0?0xff9a52:0xffdfbb,scale*.64f);
            }
        }
        sparks(m,buffers,fist,age,weight,1);
    }

    static void sparks(MatrixStack m, VertexConsumerProvider buffers, Vector3f fist,
                       float age, float weight, float units) {
        if (age<0 || age>=4) return;
        m.push();
        m.translate(fist.x,fist.y,fist.z);
        m.scale(units,units,units);
        var vc=FX.buffer(buffers);
        float t=age/4, fade=1-t;
        Vec3d center=new Vec3d(0,0,.055);
        for (int i=0;i<9;i++) {
            double angle=.52+i*.64;
            Vec3d dir=new Vec3d(Math.cos(angle),Math.sin(angle),0);
            double radius=.105+(.29+.04*(i%3))*(1-fade*fade);
            stroke(vc,m,center.add(dir.multiply(radius)),
                    center.add(dir.multiply(radius+(.09+.045*(i%3))*fade)),
                    new Vec3d(-dir.y*.015*fade,dir.x*.015*fade,0),
                    i%3==1?0xffdc9b:0xff712d,weight*fade);
        }
        m.pop();
    }

    private static void render(WorldRenderContext ctx) {
        if (marks.isEmpty() || ctx.consumers()==null || world!=ctx.world()) return;
        var m=ctx.matrixStack();
        Vec3d camera=ctx.camera().getPos();
        float now=SkillClient.now();
        for (Mark mark:marks) {
            float age=now-mark.born;
            if (age<0 || age>=(mark.height>0?BURST_TICKS:5)) continue;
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
        for(int i=0;i<10;i++) {
            double offset=(i%2==0?1:-1)*(.23+.055*(i%4));
            Vec3d base=side.multiply(offset).add(0,.13+i*.16,0);
            Vec3d a=base.add(d.multiply(.04*(i%4)+age*.09));
            Vec3d b=base.add(d.multiply(.91-.075*(i%3))).add(0,.09,0);
            float power=k*k*(mark.forward?.85f:.39f);
            stroke(vc,m,a,b,new Vec3d(0,(i%3==0?.058:.023)*k,0),mark.tint,power);
        }
    }

    private static void burst(WorldRenderContext ctx, MatrixStack m, Mark mark, float age) {
        float t=Math.min(1,age/12), k=1-t;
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
        if (k>0) for(int side=-1;side<=1;side+=2) {
            for(int i=0;i<6;i++) {
                double a=(i-2.5)*.44+.045*(i%2);
                Vec3d dir=new Vec3d(side*Math.cos(a),Math.sin(a),0);
                double r=.22+t*(.64+.08*i);
                stroke(vc,m,dir.multiply(r),dir.multiply(r+k*(i%2==0?.66:.35)),
                        new Vec3d(-dir.y*.055*k,dir.x*.055*k,0),i%2==0?mark.tint:0xffdf8c,k);
            }
        }
        // Keep the two halves in view at melee range. Scale the graphic only,
        // so the dust and ground waves still travel in world units.
        double distance=ctx.camera().getPos().distanceTo(mark.from.add(0,mark.height*.59,0));
        if (distance<.35) return;
        float scale=(float)Math.min(1,distance*.62);
        m.scale(scale,scale,scale);
        // A delayed, lighter fracture travels out past the first peaks.
        if (age>=3 && age<12) {
            float u=(age-3)/9, fade=1-u;
            for (int side=-1;side<=1;side+=2) {
                for (int i=0;i<5;i++) {
                    double slope=(i-2)*.37;
                    double x=.49+(.48+.10*(i%3))*(1-fade*fade);
                    double y=slope*(x-.18)-.29*u*u;
                    Vec3d a=new Vec3d(side*x,y,0);
                    Vec3d b=a.add(side*.27*fade,(slope-.47*u)*.27*fade,0);
                    stroke(vc,m,a,b,new Vec3d(-side*slope*.035*fade,.035*fade,0),
                            i%2==0?0xffda79:mark.tint,.88f*fade);
                }
            }
        }
        if (age<9) fault(ctx,m,age,mark.tint);
        if (!MinecraftClient.getInstance().options.hudHidden) badge(ctx,m,age,mark.tint);
    }

    // A short inward squeeze followed by a split seismic trace. The dark
    // border stays readable against snow where additive sparks disappear.
    private static void fault(WorldRenderContext ctx, MatrixStack m, float age, int tint) {
        float squeeze=Math.max(0,1-age/1.4f);
        float release=1-Math.max(0,Math.min(1,(age-1.4f)/4));
        float travel=1-release*release;
        float fade=Math.min(1,(9-age)/5);
        float amplitude=(1-.74f*squeeze)*fade;
        float width=(.038f+.014f*release)*fade;
        float[] warm=tint==0xff6420?EMBER:GOLD;
        var vc=ctx.consumers().getBuffer(net.minecraft.client.render.RenderLayer.getEntityCutoutNoCull(WHITE));
        for (int side=-1;side<=1;side+=2) {
            double start=.24+.23*squeeze+.27*travel;
            double step=.075+.065*travel;
            double sign=side==1?1:-.78;
            for (int layer=0;layer<2;layer++) {
                double z=.02+.008*layer;
                for (int i=0;i<FAULT.length-1;i++) {
                    double x=side*(start+step*i);
                    double y=sign*amplitude*FAULT[i], next=sign*amplitude*FAULT[i+1];
                    double dx=side*step, dy=next-y;
                    double w=width*(layer==0?1:.52)/Math.hypot(dx,dy);
                    var normal=new Vector3f((float)(-dy*w),(float)(dx*w),0);
                    var a=new Vector3f((float)x,(float)y,(float)z);
                    var b=new Vector3f((float)(x+dx),(float)next,(float)z);
                    var l=new Vector3f(normal).mul(i==0?.04f:1);
                    var r=new Vector3f(normal).mul(i==FAULT.length-2?.04f:1);
                    float[] c=layer==0?INK:warm, hot=layer==0?INK:CORE;
                    FX.quad(vc,m,new Vector3f(a).sub(l),new Vector3f(b).sub(r),b.add(r),a.add(l),c,c,hot,hot);
                }
            }
        }
    }

    private static void badge(WorldRenderContext ctx, MatrixStack m, float age, int tint) {
        float settle=Math.max(0,1-age/4);
        float exit=Math.min(1,(BURST_TICKS-age)/3);
        float size=(.35f+.16f*settle*settle)*exit;
        m.translate(.59+.09*settle,Math.min(.68,.35+age*.024),.08);
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-11*settle));
        m.scale(-size,-size,size);
        EffectBillboard.symbol(m,ctx.consumers(),0,-.5f,-.5f,1);
        var tr=MinecraftClient.getInstance().textRenderer;
        m.translate(.48,-.22,.01);
        m.scale(.055f,.055f,.055f);
        tr.draw("ТРЕМОР",0,0,0xff000000|tint,false,m.peek().getPositionMatrix(),ctx.consumers(),
                net.minecraft.client.font.TextRenderer.TextLayerType.NORMAL,0xf421110a,0xf000f0);
    }

    private static void stroke(VertexConsumer vc,MatrixStack m,Vec3d a,Vec3d b,Vec3d half,int rgb,float power) {
        Vector3f tail=a.toVector3f(), tip=b.toVector3f();
        Vector3f l=a.lerp(b,.35).add(half).toVector3f(), r=a.lerp(b,.35).subtract(half).toVector3f();
        float[] dark={0,0,0}, hot={power*((rgb>>16)&255)/255f,power*((rgb>>8)&255)/255f,power*(rgb&255)/255f};
        FX.quad(vc,m,tail,l,tip,r,dark,hot,dark,hot);
        FX.quad(vc,m,tail,r,tip,l,dark,hot,dark,hot);
    }
}
