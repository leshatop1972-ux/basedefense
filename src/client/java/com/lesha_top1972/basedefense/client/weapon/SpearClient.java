package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.client.skill.SkillClient;
import com.lesha_top1972.basedefense.client.skill.SkillRig;
import com.lesha_top1972.basedefense.skill.SpearCombat;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.entity.model.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.*;
import net.minecraft.util.math.*;
import java.util.*;
import static com.lesha_top1972.basedefense.weapon.SpearSequence.beat;
import static com.lesha_top1972.basedefense.client.weapon.KatanaMotion.*;

public final class SpearClient {
    private SpearClient(){}
    private static Perspective saved;
    private static int ticks;
    private static final Map<AbstractClientPlayerEntity,State> states=new WeakHashMap<>();
    static final class State {
        final SkillRig.WeaponArms arms=new SkillRig.WeaponArms();
        SpearMotion.Rig rig;
        int stage=-1,start;
        float[] entry;
        float aim,armor,depth;
        boolean crouched;
        float age(){return ticks+MinecraftClient.getInstance().getTickDelta()-start;}
        float[] keys(float time,float speed,float cycle,float sprint,float aim){
            return SpearMotion.pose(stage,time,entry,speed,cycle,sprint,aim);
        }
    }
    static State state(AbstractClientPlayerEntity p){return states.get(p);}
    public static void init(){
        ClientPlayNetworking.registerGlobalReceiver(SpearCombat.ANIM,(c,h,b,s)->{
            int id=b.readVarInt(),stage=b.readByte(),age=b.readVarInt();
            c.execute(()->{
                if(c.world==null || c.getNetworkHandler()!=h || !(c.world.getEntityById(id) instanceof AbstractClientPlayerEntity p))return;
                if(stage<0 || stage>2){states.remove(p);return;}
                State st=states.computeIfAbsent(p,k->new State());
                st.entry=age==0 && st.stage>=0 && st.age()<beat(st.stage).length()
                        ?st.keys(st.age(),0,0,0,0):null;
                st.stage=stage;st.start=ticks-age;
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            ticks++;
            states.entrySet().removeIf(e->{
                var p=e.getKey();var st=e.getValue();
                if(p.getWorld()!=c.world || p.isRemoved() || !p.isAlive() || !SpearCombat.holding(p))return true;
                if(st.stage>=0 && ticks-st.start>=beat(st.stage).length()){st.stage=-1;st.entry=null;}
                return false;
            });
            if(c.player!=null && c.player.isAlive() && c.world!=null && SkillClient.casting(c.player.getId()))return;
            if(holdingLocal() && c.player.isAlive() && !c.player.isSleeping() && c.getCameraEntity()==c.player){
                if(saved==null)saved=c.options.getPerspective();
                perspective(c,Perspective.THIRD_PERSON_BACK);
            }else restore(c);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->{states.clear();restore(c);});
    }
    private static void perspective(MinecraftClient c,Perspective view){
        if(c.options.getPerspective()==view)return;
        c.options.setPerspective(view);
        if(c.world!=null){
            c.gameRenderer.onCameraEntitySet(view.isFirstPerson()?c.getCameraEntity():null);
            c.worldRenderer.scheduleTerrainUpdate();
        }
    }
    private static void restore(MinecraftClient c){
        if(saved!=null)perspective(c,saved);
        saved=null;
    }
    public static boolean holdingLocal(){
        var p=MinecraftClient.getInstance().player;
        return p!=null && !p.isSpectator() && SpearCombat.holding(p);
    }
    public static boolean onAttack(){
        if(!holdingLocal())return false;
        var p=MinecraftClient.getInstance().player;
        if(!p.isUsingItem() && !SkillClient.casting(p.getId()))
            ClientPlayNetworking.send(SpearCombat.INPUT,PacketByteBufs.create());
        return true;
    }
    public static boolean active(AbstractClientPlayerEntity p){
        var st=state(p);
        return st!=null && st.stage>=0 && SpearCombat.holding(p) && !SkillClient.casting(p.getId());
    }
    private static State local(){
        var c=MinecraftClient.getInstance();
        return c.player!=null && c.getCameraEntity()==c.player && active(c.player)?state(c.player):null;
    }
    public record CameraCue(float fov,float roll){}
    public static CameraCue camera(int stage,float time){
        float d=time-beat(stage).hit();
        float pull=stage==2?5.8f:stage==1?4:3;
        float widen=stage==2?4*pulse(time,1,5.8f,9):0;
        return new CameraCue(widen+pull*pulse(d,-3,0,5)-1.1f*pulse(d,-6,-3,0),
                (stage==1?-2.4f:1.35f)*(pulse(d,-4,-2,0)-pulse(d,0,1.4f,5)));
    }
    public static float fov(){
        var st=local();if(st==null)return 0;
        return camera(st.stage,st.age()).fov()
                *MinecraftClient.getInstance().options.getFovEffectScale().getValue().floatValue();
    }
    public static void bank(MatrixStack m){
        var st=local();if(st==null)return;
        float scale=MinecraftClient.getInstance().options.getFovEffectScale().getValue().floatValue();
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(scale*camera(st.stage,st.age()).roll()));
    }
    public static void face(AbstractClientPlayerEntity p,MatrixStack m,float yaw,float delta){
        if(!active(p))return;
        var st=state(p);
        float turn=MathHelper.wrapDegrees(yaw-MathHelper.lerpAngleDegrees(delta,p.prevHeadYaw,p.headYaw));
        float t=st.age();
        m.translate(0,SpearMotion.lift(st.stage,t),0);
        // Vanilla mirrors model X and Y after setupTransforms. Keep the camera and aim steady.
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(turn*SpearMotion.weight(st.stage,t)-SpearMotion.turn(st.stage,t)));
    }
    static boolean poses(AbstractClientPlayerEntity p){
        return SpearCombat.holding(p) && !SkillRig.usesHands(p) && !p.isSwimming() && !p.isFallFlying()
                && !p.isSleeping() && !p.hasVehicle() && !p.isUsingItem() && !p.isSpectator();
    }
    public static void pose(BipedEntityModel<?> model,LivingEntity entity){
        if(!(model instanceof PlayerEntityModel<?> pm) || !(entity instanceof AbstractClientPlayerEntity p) || !poses(p))return;
        var st=states.computeIfAbsent(p,k->new State());
        float delta=MinecraftClient.getInstance().getTickDelta(),t=st.age();
        float speed=Math.min(1,p.limbAnimator.getSpeed(delta));
        float cycle=p.limbAnimator.getPos(delta)*.6662f;
        st.aim=MathHelper.clamp(p.getPitch(delta),-27,31);
        float[] v=st.keys(t,speed,cycle,p.isSprinting()?1:0,st.aim);
        float w=SpearMotion.weight(st.stage,t);
        float plant=p.isOnGround()?w:0;
        var legs=step(v[12],plant,speed,p.isOnGround()?1:0,p.isInSneakingPose());
        float hip=(pm.leftLeg.pivotY+pm.rightLeg.pivotY)*.5f+legs.drop();
        float depth=(pm.leftLeg.pivotZ+pm.rightLeg.pivotZ)*.5f;
        st.crouched=p.isInSneakingPose();
        st.depth=depth;
        st.armor=p.getEquippedStack(EquipmentSlot.CHEST).isEmpty()?0:.55f;
        if(st.crouched)v[2]+=10;
        var r=SpearMotion.perform(v,hip,depth,st.armor,st.stage,t);
        st.rig=r;
        st.arms.pose(pm,r.chest(),r.right(),r.left(),r.rear(),r.lead(),v[11]*.0017f);
        pm.body.setPivot(r.neck().x,r.neck().y,r.neck().z);
        pm.body.setAngles(v[2]*DEG,v[1]*DEG,v[3]*DEG);
        pm.head.setPivot(r.neck().x,r.neck().y,r.neck().z);
        pm.head.yaw*=1-w;
        pm.hat.copyTransform(pm.head);
        pm.jacket.copyTransform(pm.body);
        float heel=plant*v[13],reach=10*MathHelper.sin(legs.angle());
        pm.leftLeg.pivotY+=legs.drop();pm.rightLeg.pivotY+=legs.drop()-heel;
        pm.leftLeg.pitch=pm.leftLeg.pitch*legs.gait()-legs.angle();
        pm.rightLeg.pitch=pm.rightLeg.pitch*legs.gait()+legs.angle();
        pm.leftLeg.roll=-legs.roll();pm.rightLeg.roll=legs.roll();
        // Pivot both feet slightly into the sweep instead of twisting the spine alone.
        float hips=(v[1]-44)*.32f*DEG*plant;
        pm.leftLeg.yaw+=hips;pm.rightLeg.yaw+=hips;
        float tuck=SpearMotion.lift(st.stage,t);
        pm.leftLeg.pitch-=.97f*tuck;
        pm.rightLeg.pitch+=.53f*tuck;
        pm.leftLeg.roll-=.12f*tuck;
        pm.rightLeg.roll+=.16f*tuck;
        st.arms.stance(pm,p,plant*(1-tuck),hip,depth,-reach,reach,heel,legs.roll()*10);
        pm.leftPants.copyTransform(pm.leftLeg);pm.rightPants.copyTransform(pm.rightLeg);
    }
}
