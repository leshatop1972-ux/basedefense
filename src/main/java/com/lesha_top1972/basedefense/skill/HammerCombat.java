package com.lesha_top1972.basedefense.skill;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.effect.ModEffects;
import com.lesha_top1972.basedefense.sound.ModSounds;
import com.lesha_top1972.basedefense.weapon.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.block.Block;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.util.*;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.*;
import static com.lesha_top1972.basedefense.weapon.HammerSequence.*;

/** Server owns the entire sequence. Input contains no target, position, phase or damage. */
public final class HammerCombat {
    private HammerCombat(){}
    public static final Identifier INPUT=new Identifier(Basedefense.MOD_ID,"hammer_input");
    public static final Identifier ANIM=new Identifier(Basedefense.MOD_ID,"hammer_anim");
    private static final Map<ServerPlayerEntity,Chain> CHAINS=new HashMap<>();
    public static final Identifier IMPACT=new Identifier(Basedefense.MOD_ID,"hammer_impact");
    public static boolean holding(PlayerEntity p){return p.getMainHandStack().getItem() instanceof HammerItem;}
    // Use the same window as the next ordinary swing. Nothing is spent
    // until the skill can actually start and the server has acquired a target.
    static boolean deferRing(ServerPlayerEntity p,int slot){
        var chain=CHAINS.get(p);
        if(chain==null)return false;
        if(!chain.matches(p))return true;
        int age=chain.clock.age(p.getServer().getTicks());
        if(age>=chain.clock.current().next)return false;
        if(chain.clock.current().canBuffer(age))chain.skillSlot=slot;
        return true;
    }
    static boolean swinging(ServerPlayerEntity p){
        var chain=CHAINS.get(p);
        return chain!=null && chain.clock.age(p.getServer().getTicks())<chain.clock.current().next;
    }
    private static boolean ready(ServerPlayerEntity p){
        return holding(p) && p.isAlive() && !p.isSpectator() && !p.isSleeping() && !p.isUsingItem()
                && !p.isSwimming() && !p.isFallFlying() && !p.hasVehicle() && !Skills.busy(p)
                && !ModEffects.isFrozen(p) && !ModEffects.isStunned(p)
                && !KatanaCombat.busy(p) && !CleaverCombat.busy(p);
    }

    private static final class Chain {
        final ItemStack stack;
        final ServerWorld world;
        final int slot;
        int skillSlot=-1;
        boolean landed;
        final Clock clock=new Clock();
        Chain(ServerPlayerEntity p){
            stack=p.getMainHandStack();
            world=p.getServerWorld();
            slot=p.getInventory().selectedSlot;
        }
        boolean matches(ServerPlayerEntity p){
            return p.getServerWorld()==world && p.getInventory().selectedSlot==slot
                    && p.getMainHandStack()==stack && ready(p);
        }
        void begin(ServerPlayerEntity p){
            landed=false;
            notifyViewers(p,clock.stage());
            if(clock.current().finisher())sound(p,ModSounds.HAMMER_GRIP,.78f,.92f);
        }
    }

    static void press(ServerPlayerEntity p){
        if(!ready(p))return;
        var chain=CHAINS.computeIfAbsent(p,Chain::new);
        if(!chain.matches(p))return;
        int now=p.getServer().getTicks();
        // A buffered skill gets first refusal on the boundary tick. Queue
        // the ordinary press as fallback if the target has moved out of range.
        if(chain.skillSlot>=0 && chain.clock.age(now)>=chain.clock.current().next){
            chain.clock.queueFallback();
            return;
        }
        if(chain.clock.press(now))chain.begin(p);
    }

    public static void init(){
        AttackEntityCallback.EVENT.register((p,w,hand,e,h)->holding(p)?ActionResult.FAIL:ActionResult.PASS);
        ServerPlayNetworking.registerGlobalReceiver(INPUT,(server,p,handler,buf,sender)->server.execute(()->{
            if(server.getPlayerManager().getPlayer(p.getUuid())!=p)return;
            var cast=Skills.active(p);
            if(cast!=null && cast.ring!=null){
                if(SkillTimeline.ringFollow(server.getTicks()-cast.start))cast.ring.follow=true;
                return;
            }
            press(p);
        }));
        ServerTickEvents.END_SERVER_TICK.register(server->{
            int now=server.getTicks();
            for(var it=CHAINS.entrySet().iterator();it.hasNext();){
                var entry=it.next();
                var p=entry.getKey();
                var chain=entry.getValue();
                var clock=chain.clock;
                if(!chain.matches(p)){
                    if(!Skills.isActive(p,Skill.METAL_RING))notifyViewers(p,-1);
                    it.remove();continue;
                }
                if(clock.expired(now)){it.remove();continue;}
                if(chain.skillSlot>=0 && clock.age(now)>=clock.current().next){
                    int slot=chain.skillSlot;
                    chain.skillSlot=-1;
                    if(Skill.METAL_RING.id.equals(Spirit.loadout(p)[slot]))Skills.use(server,p,slot);
                    if(Skills.isActive(p,Skill.METAL_RING)){it.remove();continue;}
                }
                if(clock.advance(now)){chain.begin(p);continue;}
                int age=clock.age(now);
                var beat=clock.current();
                if(age==beat.whoosh()){
                    var event=switch(beat){
                        case DRIVE -> ModSounds.HAMMER_DRIVE;
                        case HOOK -> ModSounds.HAMMER_HOOK;
                        case WHEEL -> ModSounds.HAMMER_WHEEL;
                        case ANVIL -> ModSounds.HAMMER_ANVIL;
                    };
                    sound(p,event,beat.finisher()?.72f:.63f,.98f+p.getRandom().nextFloat()*.04f);
                }
                if(age==beat.hit)strike(p,chain);
                if(age==beat.landing())surface(p,chain);
            }
        });
        EntityTrackingEvents.START_TRACKING.register((entity,viewer)->{
            if(!(entity instanceof ServerPlayerEntity p))return;
            var chain=CHAINS.get(p);
            if(chain==null || !chain.matches(p))return;
            int age=chain.clock.age(p.getServer().getTicks());
            if(age>=0 && age<chain.clock.current().length)send(viewer,p,chain.clock.stage(),age);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->CHAINS.remove(handler.player));
        ServerLifecycleEvents.SERVER_STOPPED.register(server->CHAINS.clear());
    }

    private static void notifyViewers(ServerPlayerEntity p,int stage){
        send(p,p,stage,0);
        for(var viewer:PlayerLookup.tracking(p))if(viewer!=p)send(viewer,p,stage,0);
    }
    private static void send(ServerPlayerEntity viewer,ServerPlayerEntity p,int stage,int age){
        var buf=PacketByteBufs.create();
        buf.writeVarInt(p.getId());buf.writeByte(stage);buf.writeVarInt(age);
        ServerPlayNetworking.send(viewer,ANIM,buf);
    }
    private static void sound(ServerPlayerEntity p,SoundEvent event,float volume,float pitch){
        p.getServerWorld().playSound(null,p.getX(),p.getY(),p.getZ(),event,SoundCategory.PLAYERS,volume,pitch);
    }

    private static void strike(ServerPlayerEntity p,Chain chain){
        var world=chain.world;
        var beat=chain.clock.current();
        var eye=p.getEyePos();
        var targets=world.getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(REACH),
                e->e.isAlive() && !e.isSpectator() && !e.isInvulnerable() && !BloodSwordCombat.excluded(p,e));
        // Start in the reticle. Only the first successful contact drives the large impact
        // and the sound, even if the broad part of the swing catches a whole group.
        Map<LivingEntity,Vec3d> contacts=new LinkedHashMap<>();
        for(int i=0;i<=2*beat.halfArc/3 && contacts.size()<targets.size();i++){
            int a=((i+1)/2)*3*(i%2==0?1:-1);
            var end=eye.add(Vec3d.fromPolar(p.getPitch(),p.getYaw()+a).normalize().multiply(REACH));
            Vec3d stop=null;
            for(var enemy:targets){
                if(contacts.containsKey(enemy))continue;
                var box=enemy.getBoundingBox();
                if(!MeleeRay.mayHit(eye,end,box))continue;
                if(stop==null)stop=world.raycast(new RaycastContext(eye,end,RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE,p)).getPos();
                var at=box.contains(eye)?eye:box.raycast(eye,stop).orElse(null);
                if(at!=null)contacts.put(enemy,at);
            }
        }
        int splinters=0;
        for(var entry:contacts.entrySet()){
            var e=entry.getKey();
            if(!e.isAlive() || !chain.matches(p))continue;
            boolean iron=e.getArmor()>0;
            var point=contact(p,e,entry.getValue(),beat);
            if(!e.damage(p.getDamageSources().playerAttack(p),beat.damage))continue;
            if(beat.finisher() && e.isAlive())SkillEffects.addTremor(e,2);
            if(!chain.landed)impact(p,chain,point,iron?-1:0,Direction.UP,false);
            else if(splinters++<4)world.spawnParticles(net.minecraft.particle.ParticleTypes.CRIT,
                    point.x,point.y,point.z,5,.14,.12,.14,.09);
            chain.landed=true;
        }
        if(chain.landed){
            if(!p.isCreative())chain.stack.damage(1,p,user->user.sendToolBreakStatus(Hand.MAIN_HAND));
        }else if(!beat.finisher() && chain.matches(p))surface(p,chain);
    }

    // Project just the visible burst down onto the plate's contact height. Keep the
    // original clear point if a wall separates this lower position from the eye.
    private static Vec3d contact(ServerPlayerEntity p,LivingEntity e,Vec3d hit,Beat beat){
        var box=e.getBoundingBox();
        double offset=switch(beat){case DRIVE->.61;case HOOK->.27;case WHEEL->.46;case ANVIL->.79;};
        double y=MathHelper.clamp(hit.y-offset*Math.cos(Math.toRadians(p.getPitch())),box.minY,box.maxY);
        var candidate=new Vec3d(hit.x,y,hit.z);
        var block=p.getServerWorld().raycast(new RaycastContext(p.getEyePos(),candidate,
                RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p));
        return block.getType()==HitResult.Type.MISS?candidate:hit;
    }

    // Terrain is a separate, purely cosmetic contact. The overhead stroke reaches
    // the floor two ticks after it crosses a standing target. Check the actual
    // location again: the player may already have stepped over a ledge.
    private static void surface(ServerPlayerEntity p,Chain chain){
        var eye=p.getEyePos();
        boolean down=chain.clock.current().finisher() && p.getPitch()>-18;
        var end=down?p.getPos().add(Vec3d.fromPolar(0,p.getYaw()).multiply(
                1.81-.83*MathHelper.clamp(p.getPitch()/68,0,1))).add(0,-.28,0)
                :eye.add(p.getRotationVec(1).multiply(2.06));
        var hit=chain.world.raycast(new RaycastContext(eye,end,RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,p));
        if(hit.getType()!=HitResult.Type.BLOCK || chain.landed && hit.getSide()!=Direction.UP)return;
        int state=Block.getRawIdFromState(chain.world.getBlockState(hit.getBlockPos()));
        impact(p,chain,hit.getPos(),state,hit.getSide(),chain.landed);
    }

    private static void impact(ServerPlayerEntity p,Chain chain,Vec3d at,int material,Direction face,boolean secondary){
        var beat=chain.clock.current();
        var sound=material>0?ModSounds.HAMMER_STONE:material<0 && !beat.finisher()?ModSounds.HAMMER_IRON:
                switch(beat){
                    case DRIVE->ModSounds.HAMMER_THUMP;
                    case HOOK->ModSounds.HAMMER_KNOCK;
                    case WHEEL->ModSounds.HAMMER_HEAVE;
                    case ANVIL->ModSounds.HAMMER_CRUSH;
                };
        float pitch=switch(beat){case DRIVE->1.06f;case HOOK->.97f;case WHEEL->.88f;case ANVIL->.82f;};
        chain.world.playSound(null,at.x,at.y,at.z,sound,SoundCategory.PLAYERS,
                secondary?.29f:beat.finisher()?.94f:.77f,pitch+p.getRandom().nextFloat()*.04f);
        var packet=PacketByteBufs.create();
        packet.writeVarInt(p.getId());packet.writeByte(chain.clock.stage());
        packet.writeDouble(at.x);packet.writeDouble(at.y);packet.writeDouble(at.z);
        packet.writeInt(material);packet.writeByte(face.getId());packet.writeFloat(p.getYaw());
        packet.writeBoolean(secondary);
        ServerPlayNetworking.send(p,IMPACT,packet);
        for(var viewer:PlayerLookup.tracking(p))if(viewer!=p)ServerPlayNetworking.send(viewer,IMPACT,packet);
    }
}
