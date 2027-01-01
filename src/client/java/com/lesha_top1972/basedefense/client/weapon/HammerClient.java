package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.client.skill.SkillClient;
import com.lesha_top1972.basedefense.client.skill.SkillRig;
import com.lesha_top1972.basedefense.skill.HammerCombat;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.model.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.*;
import net.minecraft.util.math.*;
import java.util.*;
import static com.lesha_top1972.basedefense.client.weapon.HammerTracks.*;
import static com.lesha_top1972.basedefense.weapon.HammerSequence.*;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;

public final class HammerClient {
    private HammerClient(){}
    private static final Map<AbstractClientPlayerEntity,State> STATES=new WeakHashMap<>();
    private static int ticks;
    static final class State {
        final HammerPath history=new HammerPath();
        final SkillRig.WeaponArms arms=new SkillRig.WeaponArms();
        final CombatStride push=new CombatStride();
        int stage=-1,start,equipped=ticks;
        float[] entry;
        int ringExit=-10;
        float entryWeight,ageAtRender,contact=-1;
        HammerMotion.Input input;
        HammerMotion.Frame frame;
        float age(){return ticks-start+MinecraftClient.getInstance().getTickDelta();}
    }
    static State state(AbstractClientPlayerEntity p){return STATES.get(p);}
    public static void beginRing(AbstractClientPlayerEntity p,int elapsed){
        var st=STATES.computeIfAbsent(p,key->new State());
        float t=HammerMotion.time(st.stage,st.age(),st.contact);
        boolean linked=elapsed==0 && st.stage>=0 && t<beat(st.stage).length;
        st.entry=linked?handoff(keys(st.stage,t,st.entry)):null;
        st.entryWeight=linked?HammerMotion.weight(st.stage,t,st.entryWeight):0;
        st.stage=-1;
        st.ringExit=-10;
        st.contact=-1;
    }
    public static void finishRing(AbstractClientPlayerEntity p,float age){
        var st=STATES.get(p);
        if(st==null || age<0)return;
        st.entry=handoff(RingMotion.at(age,st.entry));
        st.entryWeight=RingMotion.weight(age,st.entryWeight);
        st.ringExit=ticks;
    }
    public static void init(){
        ClientPlayNetworking.registerGlobalReceiver(HammerCombat.ANIM,(c,h,b,s)->{
            int id=b.readVarInt(),stage=b.readByte(),age=b.readVarInt();
            c.execute(()->{
                if(c.world==null || c.getNetworkHandler()!=h || !(c.world.getEntityById(id) instanceof AbstractClientPlayerEntity p))return;
                if(!valid(stage) || age<0 || age>=beat(stage).length){STATES.remove(p);return;}
                var st=STATES.computeIfAbsent(p,key->new State());
                float t=HammerMotion.time(st.stage,st.age(),st.contact);
                if(age!=0 || ticks-st.ringExit>1){
                    st.entry=age==0 && st.stage>=0 && t<beat(st.stage).length
                            ?handoff(keys(st.stage,t,st.entry)):null;
                    st.entryWeight=st.entry==null?0:HammerMotion.weight(st.stage,t,st.entryWeight);
                }
                st.ringExit=-10;
                st.contact=-1;
                st.stage=stage;
                st.start=ticks-age;
                st.push.reset(age);
            });
        });
        HammerImpact.init();
        HammerDisplay.init();
        ClientPlayNetworking.registerGlobalReceiver(HammerCombat.IMPACT,(c,h,b,s)->{
            int id=b.readVarInt(),stage=b.readByte();
            var at=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());
            int material=b.readInt();
            var face=Direction.byId(b.readByte());
            float yaw=b.readFloat();
            boolean secondary=b.readBoolean();
            c.execute(()->{
                if(c.world==null || c.getNetworkHandler()!=h || !valid(stage))return;
                if(c.world.getEntityById(id) instanceof AbstractClientPlayerEntity p){
                    var st=state(p);
                    if(!secondary && st!=null && st.stage==stage){
                        st.contact=Math.max(beat(stage).hit,st.age());
                    }
                }
                HammerImpact.add(c.world,at,stage,material,face,yaw,secondary);
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            ticks++;
            STATES.entrySet().removeIf(entry->{
                var p=entry.getKey();var st=entry.getValue();
                if(p.getWorld()!=c.world || p.isRemoved() || !p.isAlive() || !HammerCombat.holding(p))return true;
                if(p==c.player && st.stage>=0)
                    st.push.advance(c,poses(p) && !SkillClient.casting(p.getId()),st.stage,
                            beat(st.stage).hit-(ticks-st.start),true);
                st.history.push(new HammerPath.Root(p.getX(),p.getY(),p.getZ(),p.headYaw,p.getPitch()));
                if(st.stage>=0 && ticks-st.start>=beat(st.stage).length){
                    st.stage=-1;st.entry=null;st.entryWeight=0;
                }
                return false;
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,c)->STATES.clear());
    }
    public static boolean holdingLocal(){
        var p=MinecraftClient.getInstance().player;
        return p!=null && !p.isSpectator() && HammerCombat.holding(p);
    }
    public static boolean onAttack(){
        if(!holdingLocal())return false;
        var p=MinecraftClient.getInstance().player;
        if(poses(p) && (!SkillClient.casting(p.getId()) || canFollow(p)))
            ClientPlayNetworking.send(HammerCombat.INPUT,PacketByteBufs.create());
        return true;
    }
    private static boolean canFollow(AbstractClientPlayerEntity p){
        return com.lesha_top1972.basedefense.skill.SkillTimeline.ringFollow((int)SkillClient.ringAge(p.getId()));
    }
    static boolean poses(AbstractClientPlayerEntity p){
        return HammerCombat.holding(p) && p.isAlive() && !p.isSpectator() && !p.isUsingItem()
                && !p.isSwimming() && !p.isFallFlying() && !p.isSleeping() && !p.hasVehicle() && !SkillRig.usesHands(p);
    }
    public static void face(AbstractClientPlayerEntity p,MatrixStack m,float yaw,float delta){
        if(!poses(p))return;
        float ring=SkillClient.ringAge(p.getId());
        if(ring>=0){
            State previous=state(p);
            float[] v=RingMotion.at(ring,previous==null?null:previous.entry);
            m.translate(0,v[LIFT],0);
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-v[PIVOT]));
            return;
        }
        if(SkillClient.casting(p.getId()))return;
        var st=state(p);
        float diff=MathHelper.wrapDegrees(yaw-MathHelper.lerpAngleDegrees(delta,p.prevHeadYaw,p.headYaw));
        if(st!=null && st.stage>=0){
            float[] v=keys(st.stage,HammerMotion.time(st.stage,st.age(),st.contact),st.entry);
            m.translate(0,v[LIFT],0);
            diff-=v[PIVOT];
        }
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(diff));
    }
    public static void pose(BipedEntityModel<?> model,LivingEntity entity){
        if(!(model instanceof PlayerEntityModel<?> pm) || !(entity instanceof AbstractClientPlayerEntity p) || !poses(p))return;
        var st=STATES.computeIfAbsent(p,key->new State());
        float delta=MinecraftClient.getInstance().getTickDelta();
        float speed=Math.min(1,p.limbAnimator.getSpeed(delta));
        float cycle=p.limbAnimator.getPos(delta)*.6662f;
        float ring=SkillClient.ringAge(p.getId());
        st.ageAtRender=ring>=0?ring:st.age();
        st.input=new HammerMotion.Input(ring>=0?RingMotion.TRACK:st.stage,st.entry,st.entryWeight,MathHelper.clamp(p.getPitch(delta),-33,36),
                ring>=0?0:speed,cycle,p.isSprinting()?1:0,p.age+delta,p.getEquippedStack(EquipmentSlot.CHEST).isEmpty()?0:.6f,
                p.isOnGround(),p.isInSneakingPose(),(pm.leftLeg.pivotY+pm.rightLeg.pivotY)*.5f,
                (pm.leftLeg.pivotZ+pm.rightLeg.pivotZ)*.5f,st.contact,(ticks-st.equipped+delta)/6);
        var frame=st.frame=st.input.frame(st.ageAtRender);
        var r=frame.body();
        var v=frame.keys();
        st.arms.pose(pm,r.chest(),r.right(),r.left(),r.lead(),r.rear(),
                MathHelper.clamp(v[ROLL]*.0017f,-.17f,.17f),v[ELBOW],.09f+v[ELBOW]*.67f);
        pm.body.setPivot(r.neck().x,r.neck().y,r.neck().z);
        pm.body.setAngles(v[PITCH]*DEG,v[TWIST]*DEG,v[BANK]*DEG);
        pm.head.setPivot(r.neck().x,r.neck().y,r.neck().z);
        pm.head.yaw=frame.headYaw();
        pm.head.pitch=frame.headPitch(pm.head.pitch);
        pm.hat.copyTransform(pm.head);
        pm.jacket.copyTransform(pm.body);
        HammerFootwork.apply(st,pm,p);
    }
}
