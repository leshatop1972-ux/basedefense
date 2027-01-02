package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.client.skill.SkillClient;
import com.lesha_top1972.basedefense.client.skill.SkillRig;
import com.lesha_top1972.basedefense.skill.BloodBladesCombat;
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
import static com.lesha_top1972.basedefense.weapon.BloodBladesSequence.*;
import com.lesha_top1972.basedefense.skill.CrimsonScore;
import com.lesha_top1972.basedefense.skill.Skill;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;

public final class BloodBladesClient {
    private BloodBladesClient(){}
    private static final Map<AbstractClientPlayerEntity,State> STATES=new WeakHashMap<>();
    private static int ticks;
    static final class State {
        final BloodBladesMotion.History history=new BloodBladesMotion.History();
        final SkillRig.WeaponArms arms=new SkillRig.WeaponArms();
        final CombatStride push=new CombatStride();
        int stage=-1,start;
        float[] entry;
        float entryWeight,aim,armor,depth,baseHip,ageAtRender;
        boolean crouch,grounded;
        float speed;
        BloodBladesMotion.Rig rig;
        boolean feast;
        float local;
        void sync(AbstractClientPlayerEntity actor){
            int id=actor.getId();
            float age=SkillClient.bloodAge(id);
            if(age<0 || SkillClient.skillOf(id)!=Skill.BLOOD_FEAST.ordinal()){
                if(feast){stage=-1;entry=null;entryWeight=0;feast=false;}
                return;
            }
            int i=CrimsonScore.index(age);
            if(!feast || stage!=CrimsonScore.cut(i)){
                boolean link=i==0 && !feast && stage>=0 && age<2 && age()<beat(stage).length();
                entry=i>0?BloodBladesMotion.bridge(i):link?poseKeys(age()):null;
                entryWeight=i>0?1:link?weight(age()):0;
                stage=CrimsonScore.cut(i);
                feast=true;
            }
            local=BloodBladesMotion.local(i,age);
        }
        float turn(float t){return feast?BloodBladesMotion.feastTurn(stage,t):BloodBladesMotion.turn(stage,t);}
        float[] poseKeys(float t){
            return feast?BloodBladesMotion.feast(stage,t,entry):BloodBladesMotion.keys(stage,t,entry);
        }
        float elapsed(){return feast?local:ticks-start+MinecraftClient.getInstance().getTickDelta();}
        float age(){return BloodBladesMotion.clock(stage,elapsed());}
        float weight(float t){
            float w=BloodBladesMotion.weight(stage,t);
            return w+(1-w)*entryWeight*(t<1.65f?1:0);
        }
        BloodBladesMotion.Rig sample(float t,float pitch){
            float[] v=poseKeys(t);
            BloodBladesMotion.locomotion(v,0,0,0,pitch,weight(t));
            if(crouch)v[2]+=10;
            float support=BloodBladesMotion.plant(stage,t,weight(t),speed,grounded);
            return BloodBladesMotion.solve(v,baseHip+BloodBladesMotion.feet(stage,t,v[4],support,speed,grounded,crouch).drop(),depth,armor);
        }
    }
    static State state(AbstractClientPlayerEntity p){return STATES.get(p);}
    static boolean dashing(AbstractClientPlayerEntity p){
        var st=state(p);
        if(st==null || st.stage<0)return false;
        float d=st.elapsed()-beat(st.stage).hit();
        return d>=-4 && d<2;
    }
    public static void init(){
        BloodBladesImpact.init();
        ClientPlayNetworking.registerGlobalReceiver(BloodBladesCombat.ANIM,(c,h,b,s)->{
            int id=b.readVarInt(),stage=b.readByte(),age=b.readVarInt();
            c.execute(()->{
                if(c.world==null || c.getNetworkHandler()!=h || !(c.world.getEntityById(id) instanceof AbstractClientPlayerEntity p))return;
                if(!valid(stage) || age<0 || age>=beat(stage).length()){STATES.remove(p);return;}
                var st=STATES.computeIfAbsent(p,key->new State());
                float t=st.age();
                st.entry=age==0 && st.stage>=0 && t<beat(st.stage).length()
                        ?st.poseKeys(t):null;
                st.entryWeight=st.entry==null?0:st.weight(t);
                st.feast=false;
                st.stage=stage;
                st.start=ticks-age;
                st.push.reset(age);
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            ticks++;
            STATES.entrySet().removeIf(entry->{
                var p=entry.getKey();var st=entry.getValue();
                if(p.getWorld()!=c.world || p.isRemoved() || !p.isAlive() || !BloodBladesCombat.holding(p))return true;
                if(p==c.player && st.stage>=0 && !st.feast)
                    st.push.advance(c,poses(p) && !SkillClient.casting(p.getId()),st.stage,
                            beat(st.stage).hit()-(ticks-st.start),false);
                st.history.push(new BloodBladesMotion.Root(p.getX(),p.getY(),p.getZ(),p.headYaw,MathHelper.clamp(p.getPitch(),-30,32)));
                if(!st.feast && st.stage>=0 && ticks-st.start>=beat(st.stage).length()){
                    st.stage=-1;st.entry=null;st.entryWeight=0;
                }
                return false;
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,c)->STATES.clear());
    }
    public static boolean holdingLocal(){
        var p=MinecraftClient.getInstance().player;
        return p!=null && !p.isSpectator() && BloodBladesCombat.holding(p);
    }
    public static boolean onAttack(){
        if(!holdingLocal())return false;
        var p=MinecraftClient.getInstance().player;
        if(poses(p) && !SkillClient.casting(p.getId()))
            ClientPlayNetworking.send(BloodBladesCombat.INPUT,PacketByteBufs.create());
        return true;
    }
    static boolean poses(AbstractClientPlayerEntity p){
        return BloodBladesCombat.holding(p) && p.isAlive() && !p.isSpectator() && !p.isUsingItem()
                && !p.isSwimming() && !p.isFallFlying() && !p.isSleeping() && !p.hasVehicle() && !SkillRig.usesHands(p);
    }
    public static void face(AbstractClientPlayerEntity p,MatrixStack m,float yaw,float delta){
        if(!poses(p))return;
        if(SkillClient.bloodAge(p.getId())>=0){
            var cast=STATES.computeIfAbsent(p,k->new State());
            cast.sync(p);
            float age=cast.age();
            m.translate(0,BloodBladesMotion.lift(cast.stage,age),0);
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-BloodBladesMotion.feastTurn(cast.stage,age)));
            return;
        }
        if(SkillClient.casting(p.getId()))return;
        var st=state(p);
        float t=st==null?0:st.age();
        float diff=MathHelper.wrapDegrees(yaw-MathHelper.lerpAngleDegrees(delta,p.prevHeadYaw,p.headYaw));
        if(st!=null){
            m.translate(0,BloodBladesMotion.lift(st.stage,t),0);
            diff-=BloodBladesMotion.turn(st.stage,t);
        }
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(diff));
    }
    public static void pose(BipedEntityModel<?> model,LivingEntity entity){
        if(!(model instanceof PlayerEntityModel<?> pm) || !(entity instanceof AbstractClientPlayerEntity p) || !poses(p))return;
        var st=STATES.computeIfAbsent(p,key->new State());
        st.sync(p);
        float delta=MinecraftClient.getInstance().getTickDelta(),t=st.age(),w=st.weight(t);
        st.ageAtRender=t;
        st.aim=MathHelper.clamp(p.getPitch(delta),-30,32);
        st.armor=p.getEquippedStack(EquipmentSlot.CHEST).isEmpty()?0:.52f;
        st.crouch=p.isInSneakingPose();
        st.baseHip=(pm.leftLeg.pivotY+pm.rightLeg.pivotY)*.5f;
        st.depth=(pm.leftLeg.pivotZ+pm.rightLeg.pivotZ)*.5f;
        float speed=Math.min(1,p.limbAnimator.getSpeed(delta));
        float cycle=p.limbAnimator.getPos(delta)*.6662f;
        float[] v=st.poseKeys(t);
        if(st.feast)speed=0;
        BloodBladesMotion.locomotion(v,speed,cycle,p.isSprinting()?1:0,st.aim,w);
        if(st.crouch)v[2]+=10;
        st.grounded=p.isOnGround();
        st.speed=speed;
        float plant=BloodBladesMotion.plant(st.stage,t,w,speed,st.grounded);
        var legs=BloodBladesMotion.feet(st.stage,t,v[4],plant,speed,st.grounded,st.crouch);
        float hip=st.baseHip+legs.drop();
        var r=BloodBladesMotion.solve(v,hip,st.depth,st.armor);
        st.rig=r;
        st.arms.pose(pm,r.chest(),r.right(),r.left(),r.main().hand(),r.off().hand(),
                (v[11]-v[18])*.0014f,v[12]*.01f,v[19]*.01f);
        pm.body.setPivot(r.neck().x,r.neck().y,r.neck().z);
        pm.body.setAngles(v[2]*DEG,v[1]*DEG,v[3]*DEG);
        pm.head.setPivot(r.neck().x,r.neck().y,r.neck().z);
        pm.head.yaw=(st.stage==4?-26*pulse(t,4,7,10):v[1]*.14f)*DEG;
        pm.hat.copyTransform(pm.head);
        pm.jacket.copyTransform(pm.body);
        float tuck=BloodBladesMotion.lift(st.stage,t);
        float heel=plant*v[5]*smooth((legs.angle()+.58f)/.58f),reach=10*MathHelper.sin(legs.angle());
        pm.leftLeg.pivotY+=legs.drop();
        pm.rightLeg.pivotY+=legs.drop()-heel;
        pm.leftLeg.pitch=pm.leftLeg.pitch*legs.gait()-legs.angle()-tuck*.94f;
        pm.rightLeg.pitch=pm.rightLeg.pitch*legs.gait()+legs.angle()+tuck*.56f;
        pm.leftLeg.roll=-legs.roll()-.16f*tuck;
        pm.rightLeg.roll=legs.roll()+.13f*tuck;
        pm.leftLeg.yaw+=v[1]*.31f*DEG*plant;
        pm.rightLeg.yaw+=v[1]*.31f*DEG*plant;
        st.arms.stance(pm,p,plant*(1-tuck),hip,st.depth,-reach,reach,heel,legs.roll()*10);
        pm.leftPants.copyTransform(pm.leftLeg);pm.rightPants.copyTransform(pm.rightLeg);
    }
}
