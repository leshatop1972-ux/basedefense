package com.lesha_top1972.basedefense.skill;

import com.lesha_top1972.basedefense.sound.ModSounds;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.entity.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import com.lesha_top1972.basedefense.weapon.*;
import com.lesha_top1972.basedefense.fx.Shake;

/** Each step is swept independently. A moving target can escape a committed punch. */
public final class HandStrike {
    public static final Identifier FX=new Identifier("basedefense","hand_strike");
    final LivingEntity target;
    private final ServerWorld world;
    private final Skill skill;
    private final HandCombo combo;
    private final SkillTimeline.Cursor contacts;
    boolean striking;
    private int recover=-1;

    private HandStrike(ServerPlayerEntity p,LivingEntity e,Skill skill){
        target=e;
        world=p.getServerWorld();
        this.skill=skill;
        combo=skill.hands;
        contacts=combo.clock.start();
    }
    private static HandStrike fail(ServerPlayerEntity p,String key){
        p.sendMessage(Text.translatable("skill.basedefense.hands."+key),true);
        return null;
    }
    static HandStrike start(ServerPlayerEntity p,Skill skill){
        if(!StrengthTest.mobile(p) || p.isUsingItem() || !p.isOnGround() || p.isTouchingWater()
                || HammerCombat.swinging(p) || SpearCombat.swinging(p) || BloodBladesCombat.swinging(p)
                || KatanaCombat.busy(p) || CleaverCombat.busy(p) || KatanaCombat.committed(p)
                || CleaverCombat.committed(p) || BloodSwordCombat.committed(p))return fail(p,"stance");
        var eye=p.getEyePos();
        var aim=p.getRotationVector();
        LivingEntity best=null;
        double score=Double.MAX_VALUE;
        for(var e:p.getServerWorld().getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(5,2,5),
                v->StrengthTest.eligible(p,v))){
            var box=e.getBoundingBox();
            var offset=box.getCenter().subtract(eye);
            if(p.squaredDistanceTo(e)>20.25 || Math.abs(e.getY()-p.getY())>1.25)continue;
            boolean direct=box.expand(.12).raycast(eye,eye.add(aim.multiply(5.5))).isPresent();
            double dot=offset.normalize().dotProduct(aim);
            if(!direct && dot<.92)continue;
            double cost=offset.length()+(direct?0:7+25*(1-dot));
            if(cost<score){best=e;score=cost;}
        }
        if(best==null)return fail(p,"target");
        StrengthTest.plant(p,"basedefense:"+skill.id);
        p.setVelocity(Vec3d.ZERO);
        p.velocityModified=true;
        return new HandStrike(p,best,skill);
    }
    private void sound(Vec3d at,SoundEvent s,float volume,float pitch){
        world.playSound(null,at.x,at.y,at.z,s,SoundCategory.PLAYERS,volume,pitch);
    }
    boolean tick(ServerPlayerEntity p,int t){
        if(p.getServerWorld()!=world || !StrengthTest.mobile(p) || p.isTouchingWater() || p.isUsingItem())return false;
        if(recover>=0)return t<recover;
        var clock=combo.clock;
        if(t>clock.hit(clock.count()-1))return true;
        if(target.getWorld()!=world || target.isRemoved() || !StrengthTest.eligible(p,target)
                || p.squaredDistanceTo(target)>36 || Math.abs(p.getY()-target.getY())>1.6)return false;
        StrengthTest.face(p,target);
        if(combo==HandCombo.ECHO && t==39)sound(p.getPos(),ModSounds.HAND_DRAW,.64f,1);
        for(int i=0;i<clock.count();i++){
            int left=clock.hit(i)-t;
            if(left==4)sound(p.getPos(),ModSounds.HAND_SWEEP,.48f,combo.provoke(i)?.76f:1.2f-i*.09f);
            if(left>0 && left<=5)step(p,left,i);
            if(combo.provoke(i) && left>=13 && left<=18)step(p,left,i);
        }
        int i=contacts.poll(t);
        if(i<0)return true;
        var box=target.getBoundingBox();
        Vec3d center=box.getCenter();
        double y=Math.max(box.minY+.05,Math.min(box.maxY-.05,p.getY()+combo.height(i)));
        center=new Vec3d(center.x,y,center.z);
        Vec3d at=target.getBoundingBox().raycast(p.getEyePos(),center).orElse(center);
        if(p.getPos().subtract(at).horizontalLengthSquared()>Math.pow(combo.gap(i)+.41,2)
                || p.getEyePos().distanceTo(at)>1.78 || !p.canSee(target))return true;
        var ray=new net.minecraft.world.RaycastContext(p.getEyePos(),at,net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
                net.minecraft.world.RaycastContext.FluidHandling.NONE,p);
        if(world.raycast(ray).getType()!=net.minecraft.util.hit.HitResult.Type.MISS)return true;
        int previous=target.timeUntilRegen;
        striking=true;
        try{
            target.timeUntilRegen=0;
            if(!target.damage(p.getDamageSources().playerAttack(p),combo.damage)){
                target.timeUntilRegen=previous;
                return true;
            }
            if(target.isAlive()){
                if(combo.tremor>0)SkillEffects.addTremor(target,combo.tremor);
                if(combo.provoke(i))SkillEffects.provokeTremor(target,p);
                if(combo.vulnerability(i)>0)SkillEffects.add(target,SkillEffects.VULNERABLE,combo.vulnerability(i));
            }
        }finally{striking=false;}
        if(!target.isAlive())recover=t+7;
        boolean last=i==clock.count()-1;
        SoundEvent hit=combo.provoke(i)?ModSounds.HAND_ECHO:combo.vulnerability(i)>0?ModSounds.HAND_RISE:
                combo.right(i)?ModSounds.HAND_HOOK:ModSounds.HAND_JAB;
        sound(at,hit,last?.86f:.68f,last?1:combo==HandCombo.BREAK?1.14f:i==0?.92f:1.08f);
        Shake.send(world,at,9,combo.provoke(i)?.27f:last?.18f:.09f,last?5:3);
        var b=PacketByteBufs.create();
        b.writeByte(skill.ordinal());b.writeByte(i);b.writeDouble(at.x);b.writeDouble(at.y);b.writeDouble(at.z);b.writeFloat(p.getYaw());
        ServerPlayNetworking.send(p,FX,b);
        for(var viewer:PlayerLookup.tracking(p))if(viewer!=p)ServerPlayNetworking.send(viewer,FX,b);
        return true;
    }
    private void step(ServerPlayerEntity p,int left,int i){
        Vec3d from=p.getPos(),d=target.getPos().subtract(from).multiply(1,0,1);
        if(d.lengthSquared()<.001 || !CounterStep.supported(world,p,from))return;
        boolean retreat=left>5;
        double gap=d.length()-target.getWidth()*.5;
        double reach=retreat?1.94:combo.gap(i);
        double cap=(i==0?.86:.51)*(left==5?.48:left==1?.52:1);
        double advance=retreat?Math.max(-.16,Math.min(0,gap-reach)):Math.max(-.09,Math.min(cap,gap-reach));
        Vec3d dir=d.normalize();
        double slip=(combo.right(i)?1:-1)*(retreat?.05:left>=3?.085:.018);
        move(p,from,dir.multiply(advance).add(-dir.z*slip,0,dir.x*slip));
    }
    private void move(ServerPlayerEntity p,Vec3d from,Vec3d step){
        Vec3d safe=CounterStep.sweep(world,p,from,step);
        if(safe.squaredDistanceTo(from)<1e-6)return;
        p.move(MovementType.SELF,safe.subtract(from));
        StrengthTest.syncStride(p);
    }
}
