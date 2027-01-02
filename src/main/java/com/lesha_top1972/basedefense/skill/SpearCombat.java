package com.lesha_top1972.basedefense.skill;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.effect.ModEffects;
import com.lesha_top1972.basedefense.sound.ModSounds;
import com.lesha_top1972.basedefense.weapon.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.entity.*;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;
import java.util.*;
import static com.lesha_top1972.basedefense.weapon.SpearSequence.*;

/** Clients request one swing. Stage, reach, and damage are determined here. */
public final class SpearCombat {
    private SpearCombat(){}
    public static final Identifier INPUT=new Identifier(Basedefense.MOD_ID,"spear_input");
    public static final Identifier ANIM=new Identifier(Basedefense.MOD_ID,"spear_anim");
    public static final Identifier IMPACT=new Identifier(Basedefense.MOD_ID,"spear_impact");
    private static final Map<ServerPlayerEntity,Chain> ACTIVE=new HashMap<>();
    // Advance on the opener, even if the last chain timed out. Never derive a pose from client time.
    private static final Set<UUID> SECOND=new HashSet<>();
    private static final class Chain {
        final ItemStack stack;
        final int slot;
        final ServerWorld world;
        int stage,start,skillSlot=-1;
        final Map<UUID,Integer> contacts=new HashMap<>();
        boolean queued,alternate;
        Chain(ServerPlayerEntity p){
            stack=p.getMainHandStack();slot=p.getInventory().selectedSlot;world=p.getServerWorld();
        }
        boolean valid(ServerPlayerEntity p){
            return p.getServerWorld()==world && p.getMainHandStack()==stack && slot==p.getInventory().selectedSlot && ready(p);
        }
        int animation(){return clip(stage,alternate);}
        void begin(ServerPlayerEntity p,int index,int now){
            if(index==0){
                contacts.clear();
                alternate=SECOND.remove(p.getUuid());
                if(!alternate)SECOND.add(p.getUuid());
            }
            start=now;stage=index;queued=false;
            broadcast(p,clip(index,alternate));
            sound(p,ModSounds.SPEAR_GRIP,.243f,index==2 || index==4?.8f:1.08f);
        }
    }
    public static boolean holding(PlayerEntity p){return p.getMainHandStack().getItem() instanceof SpearItem;}
    static boolean deferStorm(ServerPlayerEntity p,int slot){
        var c=ACTIVE.get(p);
        if(c==null)return false;
        if(!c.valid(p))return true;
        int wait=beat(c.animation()).next()-(p.getServer().getTicks()-c.start);
        if(wait<=0)return false;
        if(wait<=BUFFER)c.skillSlot=slot;
        return true;
    }
    static boolean swinging(ServerPlayerEntity p){return ACTIVE.containsKey(p);}
    private static boolean ready(ServerPlayerEntity p){
        return holding(p) && p.isAlive() && !p.isSpectator() && !p.isUsingItem() && !p.isSleeping()
                && !p.isSwimming() && !p.isFallFlying() && !p.hasVehicle() && !Skills.busy(p)
                && !ModEffects.isFrozen(p) && !ModEffects.isStunned(p) && !KatanaCombat.busy(p) && !CleaverCombat.busy(p);
    }
    static void press(ServerPlayerEntity p){
        if(!ready(p))return;
        int now=p.getServer().getTicks();
        Chain c=ACTIVE.get(p);
        if(c==null){c=new Chain(p);ACTIVE.put(p,c);c.begin(p,0,now);return;}
        if(!c.valid(p))return;
        int age=now-c.start,wait=beat(c.animation()).next()-age;
        if(wait<=0 && c.skillSlot<0)c.begin(p,next(c.stage,age),now);
        else if(wait<=BUFFER)c.queued=true;
    }
    public static void init(){
        AttackEntityCallback.EVENT.register((p,w,hand,e,h)->holding(p)?ActionResult.FAIL:ActionResult.PASS);
        ServerPlayNetworking.registerGlobalReceiver(INPUT,(server,p,handler,buf,sender)->server.execute(()->{
            if(server.getPlayerManager().getPlayer(p.getUuid())==p)press(p);
        }));
        ServerTickEvents.END_SERVER_TICK.register(server->{
            int now=server.getTicks();
            for(var it=ACTIVE.entrySet().iterator();it.hasNext();){
                var entry=it.next();var p=entry.getKey();var c=entry.getValue();
                int age=now-c.start;
                if(!c.valid(p)){
                    if(!Skills.isActive(p,Skill.STORM_WING))broadcast(p,-1);
                    it.remove();continue;
                }
                var beat=beat(c.animation());
                if(c.skillSlot>=0 && age>=beat.next()){
                    int slot=c.skillSlot;
                    c.skillSlot=-1;
                    if(Skill.STORM_WING.id.equals(Spirit.loadout(p)[slot]))Skills.use(server,p,slot);
                    if(Skills.isActive(p,Skill.STORM_WING)){it.remove();continue;}
                }
                if(c.queued && age>=beat.next()){c.begin(p,next(c.stage,age),now);continue;}
                if(age>Math.max(WINDOW,beat.length())){it.remove();continue;}
                if(c.alternate && c.stage==2 && age==2)sound(p,ModSounds.SPEAR_SWEEP,.18f,.87f);
                if(c.alternate && c.stage==2 && age==7)sound(p,ModSounds.SPEAR_THRUST,.14f,1.24f);
                if(c.stage==3 && age==2)
                    sound(p,c.alternate?ModSounds.SPEAR_RETURN:ModSounds.SPEAR_RISE,.88f,1);
                if(c.stage==4 && age==3)
                    sound(p,c.alternate?ModSounds.SPEAR_VAULT:ModSounds.SPEAR_COIL,.95f,1);
                if(c.stage<3 && age==beat.hit()-(c.stage==2?4:3))
                    sound(p,switch(c.stage){case 1->ModSounds.SPEAR_SWEEP;case 2->ModSounds.SPEAR_DRIVE;default->c.alternate?ModSounds.SPEAR_SWEEP:ModSounds.SPEAR_THRUST;},
                            .184f,c.alternate?(c.stage==1?1.29f:.92f):(c.stage==0?1.21f:c.stage==1?1.08f:.94f));
                if(age==beat.hit())strike(p,c);
            }
        });
        EntityTrackingEvents.START_TRACKING.register((e,viewer)->{
            if(e instanceof ServerPlayerEntity p){
                var c=ACTIVE.get(p);
                if(c!=null && c.valid(p)){
                    int age=p.getServer().getTicks()-c.start;
                    if(age<beat(c.animation()).length())send(viewer,p,clip(c.stage,c.alternate),age);
                }
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h,s)->{ACTIVE.remove(h.player);SECOND.remove(h.player.getUuid());});
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{ACTIVE.clear();SECOND.clear();});
    }
    // Relative collision check shared with the other lunges. The local player moves via
    // vanilla movement packets, so an old network position never overwrites a dodge.
    public static Vec3d stride(PlayerEntity p,double distance,float offset){
        if(!(distance>0 && distance<=1.5) || !Float.isFinite(offset))return Vec3d.ZERO;
        var from=p.getPos();
        var step=Vec3d.fromPolar(0,p.getYaw()+offset).multiply(distance);
        return CounterStep.sweep(p.getWorld(),p,from,step).subtract(from);
    }
    private static void broadcast(ServerPlayerEntity p,int stage){
        send(p,p,stage,0);
        for(var viewer:PlayerLookup.tracking(p))if(viewer!=p)send(viewer,p,stage,0);
    }
    private static void send(ServerPlayerEntity viewer,ServerPlayerEntity p,int stage,int age){
        var b=PacketByteBufs.create();
        b.writeVarInt(p.getId());b.writeByte(stage);b.writeVarInt(age);
        ServerPlayNetworking.send(viewer,ANIM,b);
    }
    private static void sound(ServerPlayerEntity p,SoundEvent event,float volume,float pitch){
        p.getServerWorld().playSound(null,p.getX(),p.getY(),p.getZ(),event,SoundCategory.PLAYERS,volume,pitch);
    }

    private static void impact(ServerPlayerEntity p,Vec3d at,int clip,boolean gold,boolean primary){
        var buf=PacketByteBufs.create();
        buf.writeByte(clip);
        buf.writeDouble(at.x);buf.writeDouble(at.y);buf.writeDouble(at.z);
        var ray=at.subtract(p.getEyePos());
        if(ray.lengthSquared()<1e-8)ray=p.getRotationVector();
        buf.writeFloat((float)Math.toDegrees(Math.atan2(-ray.y,ray.horizontalLength())));
        buf.writeFloat((float)Math.toDegrees(Math.atan2(-ray.x,ray.z)));
        buf.writeBoolean(gold);buf.writeBoolean(primary);
        ServerPlayNetworking.send(p,IMPACT,buf);
        for(var viewer:PlayerLookup.tracking(p))if(viewer!=p)ServerPlayNetworking.send(viewer,IMPACT,buf);
    }

    private static void strike(ServerPlayerEntity p,Chain c){
        var world=c.world;
        Vec3d eye=p.getEyePos();
        int arc=beat(clip(c.stage,c.alternate)).halfArc();
        var candidates=world.getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(REACH),
                e->e.isAlive() && !e.isSpectator() && !e.isInvulnerable() && !BloodSwordCombat.excluded(p,e));
        if(candidates.isEmpty())return;
        Map<LivingEntity,Vec3d> hits=new HashMap<>();
        // Preserve nearest-body ordering. For a target under the reticle, use that exact
        // ray for the tip bonus, even if the sweep grazes a nearer corner of the box.
        Map<LivingEntity,Vec3d> center=new HashMap<>();
        // Trace the blade fan against real block shapes. Both openers stop at the nearest body, the final cut pierces in a line.
        for(int angle=-arc;angle<=arc;angle+=3){
            Vec3d end=eye.add(Vec3d.fromPolar(p.getPitch(),p.getYaw()+angle).normalize().multiply(REACH+1e-6));
            Vec3d stop=null;
            for(var e:candidates){
                var box=e.getBoundingBox();
                if(!MeleeRay.mayHit(eye,end,box))continue;
                if(stop==null)stop=world.raycast(new RaycastContext(eye,end,RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE,p)).getPos();
                var contact=box.contains(eye)?eye:box.raycast(eye,stop).orElse(null);
                if(contact!=null){
                    hits.merge(e,contact,(a,b)->eye.squaredDistanceTo(a)<=eye.squaredDistanceTo(b)?a:b);
                    if(angle==0)center.put(e,contact);
                }
            }
        }
        boolean landed=false,tip=false;
        int shown=0;
        for(var hit:hits.entrySet().stream().sorted(Comparator.comparingDouble(h->eye.squaredDistanceTo(h.getValue()))).toList()){
            var e=hit.getKey();
            if(!e.isAlive() || !c.valid(p))continue;
            var point=center.getOrDefault(e,hit.getValue());
            double d=Math.min(REACH,eye.distanceTo(point));
            float amount=damage(d)+EnchantmentHelper.getAttackDamage(c.stack,e.getGroup());
            // Let the follow-up connect only inside our own previous damage window.
            int now=p.getServer().getTicks();
            int regen=e.timeUntilRegen;
            Integer last=c.contacts.get(e.getUuid());
            boolean follow=last!=null && now-last<10 && regen>10 && e.getAttacker()==p;
            if(follow)e.timeUntilRegen=0;
            boolean dealt=e.damage(world.getDamageSources().playerAttack(p),amount);
            if(follow && !dealt)e.timeUntilRegen=regen;
            if(dealt){
                c.contacts.put(e.getUuid(),now);
                int fire=EnchantmentHelper.getFireAspect(p);
                if(fire>0)e.setOnFireFor(4*fire);
                EnchantmentHelper.onTargetDamaged(p,e);
                if(shown<4)impact(p,point,c.animation(),tipRange(d),shown++==0);
                landed=true;tip|=tipRange(d);
                world.spawnParticles(ParticleTypes.CRIT,e.getX(),e.getBodyY(.58),e.getZ(),tipRange(d)?8:3,.13,.16,.13,.07);
            }
            if(c.stage==0)break;
        }
        if(landed){
            if(tip || c.stage==4)sound(p,tip?ModSounds.SPEAR_CHIME:ModSounds.SPEAR_PUNCH,.74f,c.stage==4?.86f:1);
            else sound(p,ModSounds.SPEAR_HIT,.274f,c.stage==2?.81f:1);
            if(!p.getAbilities().creativeMode)c.stack.damage(1,p,user->user.sendToolBreakStatus(Hand.MAIN_HAND));
        }
    }
}
