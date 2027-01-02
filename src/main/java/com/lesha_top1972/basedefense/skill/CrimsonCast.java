package com.lesha_top1972.basedefense.skill;

import com.lesha_top1972.basedefense.effect.ModEffects;
import com.lesha_top1972.basedefense.fx.Shake;
import com.lesha_top1972.basedefense.sound.ModSounds;
import com.lesha_top1972.basedefense.weapon.BloodBladesSequence;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.entity.*;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.item.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import java.util.*;
import static com.lesha_top1972.basedefense.skill.CrimsonScore.*;

public final class CrimsonCast {
    public static final Identifier FX=new Identifier("basedefense","crimson_cast");
    final LivingEntity target;
    private final ServerPlayerEntity owner;
    private final ServerWorld world;
    private final ItemStack stack;
    private final int slot;
    private final boolean bow;
    private final SkillTimeline.Cursor cuts=FEAST.start();
    private boolean launched;
    private int recover=-1;
    boolean striking;
    private static final List<Flight> flying=new ArrayList<>();

    static void init(){
        ServerTickEvents.END_SERVER_TICK.register(server->{
            for(int i=flying.size()-1;i>=0;i--)if(flying.get(i).tick(server.getTicks()))flying.remove(i);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(s->flying.clear());
    }
    private CrimsonCast(ServerPlayerEntity p,LivingEntity foe,boolean bow){
        owner=p;target=foe;world=p.getServerWorld();this.bow=bow;
        stack=p.getMainHandStack();slot=p.getInventory().selectedSlot;
    }
    private static CrimsonCast fail(ServerPlayerEntity p,String id){
        p.sendMessage(Text.translatable("skill.basedefense.crimson."+id),true);
        return null;
    }
    private static boolean eligible(ServerPlayerEntity p,LivingEntity e){
        return e.getWorld()==p.getWorld() && !e.isRemoved() && StrengthTest.eligible(p,e)
                && !(e instanceof TameableEntity pet && pet.isTamed());
    }
    static CrimsonCast start(ServerPlayerEntity p,Skill skill){
        boolean bow=skill==Skill.BLOOD_SQUALL;
        if(bow?!p.getMainHandStack().isOf(Items.BOW):!BloodBladesCombat.holding(p))
            return fail(p,bow?"bow":"blades");
        if(!StrengthTest.mobile(p) || !p.isOnGround() || p.isTouchingWater() || p.isUsingItem()
                || (!bow && BloodBladesCombat.feastDelay(p)>0))return fail(p,"stance");
        Vec3d eye=p.getEyePos(),dir=p.getRotationVector();
        double range=bow?24:5.5,best=Double.MAX_VALUE;
        LivingEntity foe=null;
        for(var e:p.getServerWorld().getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(range,bow?10:2,range),
                v->v!=p && v.isAlive())){
            var box=e.getBoundingBox();
            var d=box.getCenter().subtract(eye);
            if(p.squaredDistanceTo(e)>range*range || (!bow && Math.abs(p.getY()-e.getY())>1.4))continue;
            boolean direct=box.expand(.16).raycast(eye,eye.add(dir.multiply(range+1))).isPresent();
            double dot=dir.dotProduct(d.normalize());
            if(!direct && (dot<(bow?.985:.88) || !(e instanceof HostileEntity)))continue;
            double cost=d.length()+(direct?0:30+200*(1-dot));
            if(cost<best && eligible(p,e)){best=cost;foe=e;}
        }
        if(foe==null)return fail(p,"target");
        if(!bow)BloodBladesCombat.enterFeast(p);
        StrengthTest.plant(p,"basedefense:"+skill.id);
        p.setVelocity(Vec3d.ZERO);p.velocityModified=true;
        var cast=new CrimsonCast(p,foe,bow);
        cast.play(p.getPos(),bow?ModSounds.BLOODLETTER_SUMMON:ModSounds.BLADES_DRAW,.56f,bow?1.18f:.86f);
        return cast;
    }
    private void play(Vec3d at,SoundEvent sound,float gain,float pitch){
        world.playSound(null,at.x,at.y,at.z,sound,SoundCategory.PLAYERS,gain,pitch);
    }
    boolean tick(ServerPlayerEntity p,int t){
        if(p!=owner || world!=p.getServerWorld() || !StrengthTest.mobile(p) || p.isUsingItem() || p.isTouchingWater()
                || p.getInventory().selectedSlot!=slot || p.getMainHandStack()!=stack || stack.isEmpty())return false;
        if(launched)return true;
        if(recover>=0)return t<recover;
        if(!eligible(p,target) || p.squaredDistanceTo(target)>(bow?28*28:64))return false;
        StrengthTest.face(p,target);
        if(bow){
            for(int i=0;i<COUNT;i++)if(t==form(i))
                play(crown(p.getPos(),i),ModSounds.BLOODLETTER_SPEAR_FORM,.14f,.79f+i*.072f);
            if(t==5)play(p.getPos(),ModSounds.CRIMSON_CROWN,.61f,1);
            if(t>=RELEASE){launched=true;release();}
            return true;
        }
        if(Math.abs(p.getY()-target.getY())>1.7)return false;
        int n=index(t),left=FEAST.hit(n)-t;
        if(left==4)play(p.getPos(),switch(cut(n)){
            case 1,5 -> ModSounds.BLADES_FALL;
            case 3,4 -> ModSounds.BLADES_TURN;
            case 6 -> ModSounds.BLADES_CROSS;
            default -> ModSounds.BLADES_RISE;
        },.66f,n==6?.81f:1.16f-.04f*n);
        if(left>0 && left<=8)move(n,left);
        int i=cuts.poll(t);
        if(i<0)return true;
        Vec3d center=target.getBoundingBox().getCenter();
        Vec3d at=target.getBoundingBox().raycast(p.getEyePos(),center).orElse(center);
        if(at.distanceTo(p.getEyePos())<=BloodBladesSequence.REACH && clear(p.getEyePos(),at)){
            if(hit(target,i,at) && (i==6 || !target.isAlive()))recover=t+(i==6?18:7);
        }
        return true;
    }
    private void move(int i,int left){
        var from=owner.getPos();
        var d=target.getPos().subtract(from).multiply(1,0,1);
        if(d.lengthSquared()<.001 || !CounterStep.supported(world,owner,from))return;
        double gap=d.length()-target.getWidth()*.5;
        double side=switch(i){case 0,3,5->1;case 6->0;default->-1;};
        double step=advance(i,left,gap);
        var f=d.normalize();
        double lateral=side*(left>4?.068:left==1?0:i==3?.37:.19);
        Vec3d safe=CounterStep.sweep(world,owner,from,f.multiply(step).add(-f.z*lateral,0,f.x*lateral));
        if(safe.squaredDistanceTo(from)<1e-6)return;
        owner.move(MovementType.SELF,safe.subtract(from));
        StrengthTest.syncStride(owner);
    }
    private boolean clear(Vec3d a,Vec3d b){
        return world.raycast(new RaycastContext(a,b,RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,owner)).getType()==HitResult.Type.MISS;
    }
    private boolean hit(LivingEntity e,int i,Vec3d at){
        int before=e.timeUntilRegen;
        striking=true;
        try{
            e.timeUntilRegen=0;
            if(!e.damage(owner.getDamageSources().playerAttack(owner),DAMAGE)){
                e.timeUntilRegen=before;
                return false;
            }
            ModEffects.addBleed(e,owner,bow?3:units(i));
            if(!bow && raises(i))ModEffects.raiseBleed(e,owner);
        }finally{striking=false;}
        if(!bow || i%3==0)play(at,bow?ModSounds.BLOODLETTER_SPEAR_HIT:ModSounds.BLADES_HIT,
                bow?.36f:.69f,i==6?.76f:.91f+.057f*i);
        if(!bow){
            play(at,ModSounds.CRIMSON_IMPALE,i==6?.71f:.39f,1.21f-.072f*i);
            Shake.send(world,at,11,i==6?.33f:raises(i)?.22f:.14f,i==6?7:4);
        }
        emit(bow?2:3,i,at,e.getPos(),0);
        return true;
    }
    private void release(){
        var enemies=new ArrayList<LivingEntity>();
        enemies.add(target);
        var nearby=world.getEntitiesByClass(HostileEntity.class,target.getBoundingBox().expand(7),
                e->e!=target && e.squaredDistanceTo(target)<=49 && owner.squaredDistanceTo(e)<=28*28 && eligible(owner,e));
        nearby.sort(Comparator.comparingDouble(e->e.squaredDistanceTo(target)));
        enemies.addAll(nearby);
        Vec3d root=owner.getPos();
        play(root,SoundEvents.ENTITY_ARROW_SHOOT,.83f,.94f);
        play(root,ModSounds.CRIMSON_VOLLEY,.91f,1);
        var center=target.getBoundingBox().getCenter();
        emit(0,0,owner.getEyePos(),center,flight(center.distanceTo(owner.getEyePos())));
        for(int i=0;i<COUNT;i++){
            var e=enemies.get(recipient(i,enemies.size()));
            Vec3d from=crown(root,i),to=e.getBoundingBox().getCenter();
            if(!clear(root.add(0,1.4,0),from))from=owner.getEyePos();
            int length=flight(from.distanceTo(to));
            emit(1,i,from,to,length);
            flying.add(new Flight(e,i,from,to,length,owner.getServer().getTicks()));
        }
    }
    // Ballistic after release. Slot changes no longer recall the volley.
    private final class Flight {
        final LivingEntity foe;
        final int i,length,born;
        final Vec3d from,to;
        Flight(LivingEntity e,int i,Vec3d from,Vec3d to,int length,int born){
            foe=e;this.i=i;this.from=from;this.to=to;this.length=length;this.born=born;
        }
        boolean tick(int now){
            int age=now-born;
            if(age<=0)return false;
            if(owner.isRemoved() || owner.getWorld()!=world || !owner.isAlive())return true;
            var a=path(from,to,(age-1.)/length);
            var b=path(from,to,age/(double)length);
            var box=foe.getBoundingBox().expand(.12);
            var contact=box.contains(a)?Optional.of(a):box.raycast(a,b);
            var stop=world.raycast(new RaycastContext(a,contact.orElse(b),RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE,owner));
            if(stop.getType()!=HitResult.Type.MISS){
                emit(4,i,stop.getPos(),to,0);
                return true;
            }
            if(contact.isPresent() && foe.getWorld()==world && foe.isAlive() && !foe.isRemoved()
                    && !foe.isSpectator() && !owner.isTeammate(foe)){
                if(!hit(foe,i,contact.get()))emit(4,i,contact.get(),to,0);
                return true;
            }
            return age>=length;
        }
    }
    private void emit(int kind,int i,Vec3d a,Vec3d b,int duration){
        var buf=PacketByteBufs.create();
        buf.writeVarInt(owner.getId()).writeByte(kind).writeByte(i).writeByte(duration);
        for(var v:List.of(a,b))buf.writeDouble(v.x).writeDouble(v.y).writeDouble(v.z);
        ServerPlayNetworking.send(owner,FX,buf);
        for(var player:PlayerLookup.tracking(owner))if(player!=owner)ServerPlayNetworking.send(player,FX,buf);
    }
}
