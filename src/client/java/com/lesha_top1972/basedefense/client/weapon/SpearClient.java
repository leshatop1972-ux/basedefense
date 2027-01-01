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
    static float now(){return ticks+MinecraftClient.getInstance().getTickDelta();}
    private static final Map<AbstractClientPlayerEntity,State> states=new WeakHashMap<>();
    static final class State {
        final SkillRig.WeaponArms arms=new SkillRig.WeaponArms();
        SpearMotion.Rig rig;
        final HammerPath history=new HammerPath();
        int stage=-1,start;
        float[] entry,stormEntry,stormExit;
        int exitTime;
        float aim,armor,depth,entryWeight,entryWidth;
        float framing(float t){
            float k=KatanaMotion.smooth(t/4);
            return SpearMotion.framing(stage,t)+entryWidth*(1-k);
        }
        boolean crouched,stepStopped;
        float age(){return SpearMotion.clock(stage,(ticks-start)+MinecraftClient.getInstance().getTickDelta());}
        float weight(float time){
            float w=SpearMotion.weight(stage,time);
            return w+(1-w)*entryWeight*(time<2?1:0);
        }
        float[] keys(float time,float speed,float cycle,float sprint,float aim){
            return SpearMotion.pose(stage,time,entry,speed,cycle,sprint,aim,weight(time));
        }
    }
    static State state(AbstractClientPlayerEntity p){return states.get(p);}
    public static void beginStorm(AbstractClientPlayerEntity p,int elapsed){
        State st=states.computeIfAbsent(p,k->new State());
        st.stormEntry=elapsed==0 && st.stage>=0 && st.age()<beat(st.stage).length()
                ?st.keys(st.age(),0,0,0,st.aim):null;
        st.stormExit=null;
        st.stage=-1;
        st.entry=null;
        st.entryWeight=st.entryWidth=0;
    }

    public static void finishStorm(AbstractClientPlayerEntity p,float age){
        State st=states.computeIfAbsent(p,k->new State());
        st.stormExit=StormMotion.pose(age);
        st.exitTime=ticks;
    }

    public static void init(){
        SpearView.init();
        SpearImpact.init();
        ClientPlayNetworking.registerGlobalReceiver(SpearCombat.ANIM,(c,h,b,s)->{
            int id=b.readVarInt(),stage=b.readByte(),age=b.readVarInt();
            c.execute(()->{
                if(c.world==null || c.getNetworkHandler()!=h || !(c.world.getEntityById(id) instanceof AbstractClientPlayerEntity p))return;
                if(!com.lesha_top1972.basedefense.weapon.SpearSequence.validClip(stage)){states.remove(p);return;}
                State st=states.computeIfAbsent(p,k->new State());
                st.entry=age==0 && st.stage>=0 && st.age()<beat(st.stage).length()
                        ?st.keys(st.age(),0,0,0,0):null;
                st.entryWidth=st.entry==null?0:st.framing(st.age());
                st.entryWeight=st.entry==null?0:st.weight(st.age());
                if(age==0 && st.stormExit!=null && ticks-st.exitTime<=2){
                    st.entry=st.stormExit;
                    st.entryWeight=1;
                }
                st.stormExit=null;
                st.stage=stage;st.start=ticks-age;st.stepStopped=age!=0;
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            ticks++;
            forwardStep(c);
            states.entrySet().removeIf(e->{
                var p=e.getKey();var st=e.getValue();
                if(p.getWorld()!=c.world || p.isRemoved() || !p.isAlive() || !SpearCombat.holding(p))return true;
                st.history.push(new HammerPath.Root(p.getX(),p.getY(),p.getZ(),p.headYaw,p.getPitch()));
                if(st.stage>=0 && ticks-st.start>=beat(st.stage).length()){st.stage=-1;st.entry=null;st.entryWeight=0;st.entryWidth=0;}
                return false;
            });
            if(c.player!=null && c.player.isAlive() && c.world!=null && SkillClient.casting(c.player.getId()))return;
            if((holdingLocal() || BloodBladesClient.holdingLocal() || HammerClient.holdingLocal()) && c.player.isAlive() && !c.player.isSleeping() && c.getCameraEntity()==c.player){
                if(saved==null)saved=c.options.getPerspective();
                perspective(c,Perspective.THIRD_PERSON_BACK);
            }else restore(c);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->{states.clear();restore(c);});
    }
    private static void forwardStep(MinecraftClient c){
        var p=c.player;
        if(p==null || !active(p) || p!=c.getCameraEntity())return;
        var st=state(p);
        var beat=beat(st.stage);
        int age=ticks-st.start;
        if(st.stepStopped || beat.step(age)<=0)return;
        double step=beat.forwardStep(age,p.input.movementForward,p.input.movementSideways);
        if(step<=0 || c.currentScreen!=null || !poses(p) || !p.isOnGround() || p.isSneaking()
                || p.input.jumping || p.hasPassengers() || p.isTouchingWater() || p.isInLava()
                || p.getAbilities().flying){
            st.stepStopped=true;
            return;
        }
        Vec3d from=p.getPos();
        var delta=SpearCombat.stride(p,step,0);
        if(delta.lengthSquared()>1e-8)p.move(MovementType.SELF,delta);
        if(from.distanceTo(p.getPos())<step-.001)st.stepStopped=true;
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
    // The shoulder camera must not recoil at the start of a buffered clip.
    // Keep the camera hooks available for future skill choreography.
    public record CameraCue(float fov,float roll){}
    private static final CameraCue STEADY=new CameraCue(0,0);
    public static CameraCue camera(int stage,float time){return STEADY;}
    public static float fov(){return STEADY.fov();}
    public static void bank(MatrixStack m){}
    public static void face(AbstractClientPlayerEntity p,MatrixStack m,float yaw,float delta){
        float storm=SkillClient.stormAge(p.getId());
        if(storm>=0 && poses(p))m.translate(0,StormMotion.lift(storm),0);
        if(!poses(p) || SkillClient.casting(p.getId()))return;
        var st=state(p);
        float turn=MathHelper.wrapDegrees(yaw-MathHelper.lerpAngleDegrees(delta,p.prevHeadYaw,p.headYaw));
        float t=st==null?0:st.age();
        if(st!=null)m.translate(0,SpearMotion.lift(st.stage,t),0);
        // Vanilla mirrors model X and Y after setupTransforms. Keep the camera and aim steady.
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(turn-(st==null?0:SpearMotion.turn(st.stage,t))));
    }
    static boolean poses(AbstractClientPlayerEntity p){
        return SpearCombat.holding(p) && !SkillRig.usesHands(p) && !p.isSwimming() && !p.isFallFlying()
                && !p.isSleeping() && !p.hasVehicle() && !p.isUsingItem() && !p.isSpectator();
    }
    public static void pose(BipedEntityModel<?> model,LivingEntity entity){
        if(!(model instanceof PlayerEntityModel<?> pm) || !(entity instanceof AbstractClientPlayerEntity p) || !poses(p))return;
        var st=states.computeIfAbsent(p,k->new State());
        float delta=MinecraftClient.getInstance().getTickDelta(),t=st.age();
        float age=SkillClient.stormAge(p.getId());
        boolean storm=age>=0;
        if(storm)t=age;
        float speed=Math.min(1,p.limbAnimator.getSpeed(delta));
        float cycle=p.limbAnimator.getPos(delta)*.6662f;
        st.aim=MathHelper.clamp(p.getPitch(delta),-27,31);
        float[] v=storm?StormMotion.pose(t):st.keys(t,speed,cycle,p.isSprinting()?1:0,st.aim);
        if(storm && st.stormEntry!=null)WeaponTransfer.sweep(v,st.stormEntry,t);
        float w=storm?1:st.weight(t);
        float plant=p.isOnGround()?w:0;
        var legs=step(v[12],plant,speed,p.isOnGround()?1:0,p.isInSneakingPose());
        float hip=(pm.leftLeg.pivotY+pm.rightLeg.pivotY)*.5f+legs.drop();
        float depth=(pm.leftLeg.pivotZ+pm.rightLeg.pivotZ)*.5f;
        st.crouched=p.isInSneakingPose();
        st.depth=depth;
        st.armor=p.getEquippedStack(EquipmentSlot.CHEST).isEmpty()?0:.55f;
        if(st.crouched)v[2]+=10;
        var r=storm?StormMotion.rig(v,hip,depth,st.armor,t):SpearMotion.perform(v,hip,depth,st.armor,st.stage,t);
        st.rig=r;
        float free=storm?StormMotion.release(t):SpearMotion.release(st.stage,t);
        float elbow=MathHelper.clamp(v[8]/80,-.2f,.45f)*w;
        st.arms.pose(pm,r.chest(),r.right(),r.left(),r.rear(),r.lead(),v[11]*.0017f,elbow,.46f*free-.25f*elbow);
        pm.body.setPivot(r.neck().x,r.neck().y,r.neck().z);
        pm.body.setAngles(v[2]*DEG,v[1]*DEG,v[3]*DEG);
        pm.head.setPivot(r.neck().x,r.neck().y,r.neck().z);
        // Lead the turn with the eyes and limit neck twist at the ends of broad cuts.
        float glance=st.stage==1?24:st.stage==4?-24:st.stage==5?17:0;
        float look=glance*pulse(t,0,st.stage==5?4:2,st.stage==5?8:5);
        if(!storm && st.stage>=6){
            float d=t-beat(st.stage).hit();
            look=(st.stage==6?-24:st.stage==8?29:st.stage==9?-34:12)*pulse(d,-8,-3,0);
            pm.head.pitch+=v[2]*.18f*DEG*w;
        }
        if(storm){
            look=37*pulse(t,20,24,34)-25*pulse(t,34,40,47);
            pm.head.pitch=(v[2]*.23f+21*StormMotion.lift(t))*DEG;
        }
        pm.head.yaw=w*DEG*MathHelper.clamp(look,v[1]-83,v[1]+83);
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
        float tuck=storm?StormMotion.lift(t)*.85f:SpearMotion.lift(st.stage,t);
        float scissor=st.stage==5?pulse(t,2.35f,5,8.7f):0;
        if(st.stage==9)scissor=-.39f*pulse(t,3.5f,7,10.8f);
        if(!storm && st.stage>=6){
            float d=t-beat(st.stage).hit();
            float set=plant*pulse(d,-5,-2,1);
            float pivot=st.stage==6 || st.stage==9?-1:1;
            pm.leftLeg.yaw+=pivot*.26f*set;
            pm.rightLeg.yaw-=pivot*.16f*set;
            pm.leftLeg.pivotY-=set*(st.stage==7?1.8f:.76f);
        }
        if(storm)scissor=StormMotion.scissor(t);
        pm.leftLeg.pitch-=.97f*tuck-1.65f*scissor;
        pm.rightLeg.pitch+=.53f*tuck-1.73f*scissor;
        pm.leftLeg.roll-=.12f*tuck;
        pm.rightLeg.roll+=.16f*tuck;
        st.arms.stance(pm,p,plant*(1-tuck),hip,depth,-reach,reach,heel,legs.roll()*10);
        pm.leftPants.copyTransform(pm.leftLeg);pm.rightPants.copyTransform(pm.rightLeg);
    }
}
