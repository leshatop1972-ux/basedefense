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
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.util.*;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Vector3f;
import java.util.*;
import static com.lesha_top1972.basedefense.weapon.BloodBladesSequence.*;

/** Server owns the entire sequence. Input contains no target, position, phase or damage. */
public final class BloodBladesCombat {
    private BloodBladesCombat(){}
    public static final Identifier INPUT=new Identifier(Basedefense.MOD_ID,"blood_blades_input");
    public static final Identifier ANIM=new Identifier(Basedefense.MOD_ID,"blood_blades_anim");
    public static final Identifier CUT=new Identifier(Basedefense.MOD_ID,"blood_blades_cut");
    private static final Map<ServerPlayerEntity,Chain> CHAINS=new HashMap<>();
    private static final DustParticleEffect DROPS=new DustParticleEffect(new Vector3f(.67f,.015f,.046f),.68f);

    public static boolean holding(PlayerEntity p){return p.getMainHandStack().getItem() instanceof BloodBladesItem;}
    static int feastDelay(ServerPlayerEntity p){
        var chain=CHAINS.get(p);
        if(chain==null || !chain.matches(p))return 0;
        return Math.max(0,beat(chain.stage).next()-(p.getServer().getTicks()-chain.start));
    }
    static void enterFeast(ServerPlayerEntity p){CHAINS.remove(p);}
    static void afterFeast(ServerPlayerEntity p){
        if(!ready(p))return;
        var chain=new Chain(p);
        CHAINS.put(p,chain);
        chain.begin(p,0,p.getServer().getTicks());
    }
    static boolean swinging(ServerPlayerEntity p){return CHAINS.containsKey(p);}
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
        int stage,start;
        boolean buffered;
        Chain(ServerPlayerEntity p){
            stack=p.getMainHandStack();
            world=p.getServerWorld();
            slot=p.getInventory().selectedSlot;
        }
        boolean matches(ServerPlayerEntity p){
            return p.getServerWorld()==world && p.getInventory().selectedSlot==slot
                    && p.getMainHandStack()==stack && ready(p);
        }
        void begin(ServerPlayerEntity p,int index,int now){
            stage=index;
            start=now;
            buffered=false;
            notifyViewers(p,stage);
            if(finisher(stage))sound(p,ModSounds.BLADES_DRAW,.65f,1);
        }
    }

    public static void init(){
        AttackEntityCallback.EVENT.register((p,w,hand,e,h)->holding(p)?ActionResult.FAIL:ActionResult.PASS);
        ServerPlayNetworking.registerGlobalReceiver(INPUT,(server,p,handler,buf,sender)->server.execute(()->{
            if(server.getPlayerManager().getPlayer(p.getUuid())!=p || !ready(p))return;
            int now=server.getTicks();
            var chain=CHAINS.get(p);
            if(chain==null){
                chain=new Chain(p);
                CHAINS.put(p,chain);
                chain.begin(p,0,now);
                return;
            }
            if(!chain.matches(p))return;
            int age=now-chain.start;
            if(age>=beat(chain.stage).next())chain.begin(p,next(chain.stage,age),now);
            else if(canBuffer(chain.stage,age))chain.buffered=true;
        }));
        ServerTickEvents.END_SERVER_TICK.register(server->{
            int now=server.getTicks();
            for(var it=CHAINS.entrySet().iterator();it.hasNext();){
                var entry=it.next();
                var p=entry.getKey();
                var chain=entry.getValue();
                int age=now-chain.start;
                if(!chain.matches(p)){
                    notifyViewers(p,-1);it.remove();continue;
                }
                var beat=beat(chain.stage);
                if(age>WINDOW){it.remove();continue;}
                if(chain.buffered && age>=beat.next()){
                    chain.begin(p,next(chain.stage,age),now);continue;
                }
                int lead=switch(chain.stage){case 2->2;case 4,6->4;default->3;};
                if(age==beat.hit()-lead){
                    var event=switch(chain.stage){
                        case 0,2 -> ModSounds.BLADES_RISE;
                        case 1,5 -> ModSounds.BLADES_FALL;
                        case 3,4 -> ModSounds.BLADES_TURN;
                        default -> ModSounds.BLADES_CROSS;
                    };
                    float pitch=switch(chain.stage){
                        case 2 -> 1.24f;
                        case 3 -> 1.15f;
                        case 4 -> .96f;
                        case 5 -> .88f;
                        default -> 1;
                    };
                    sound(p,event,finisher(chain.stage)?.76f:.68f,pitch-.02f+p.getRandom().nextFloat()*.04f);
                }
                if(age==beat.hit())strike(p,chain);
            }
        });
        EntityTrackingEvents.START_TRACKING.register((entity,viewer)->{
            if(!(entity instanceof ServerPlayerEntity p))return;
            var chain=CHAINS.get(p);
            if(chain==null || !chain.matches(p))return;
            int age=p.getServer().getTicks()-chain.start;
            if(age>=0 && age<beat(chain.stage).length())send(viewer,p,chain.stage,age);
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

    private static void cut(ServerPlayerEntity viewer,ServerPlayerEntity p,Vec3d at,int stage){
        var b=PacketByteBufs.create();
        b.writeDouble(at.x).writeDouble(at.y).writeDouble(at.z).writeByte(stage).writeFloat(p.getYaw());
        ServerPlayNetworking.send(viewer,CUT,b);
    }

    private static void strike(ServerPlayerEntity p,Chain chain){
        var world=chain.world;
        var beat=beat(chain.stage);
        var targets=world.getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(REACH),
                e->e.isAlive() && !e.isSpectator() && !e.isInvulnerable() && !BloodSwordCombat.excluded(p,e));
        if(targets.isEmpty())return;
        var eye=p.getEyePos();
        // Trace once per angle, keep only one contact per victim even where both edges cross.
        Map<LivingEntity,Vec3d> contacts=new LinkedHashMap<>();
        // Start at the reticle so a frontal strike marks the centre, not the far edge.
        for(int i=0;i<=2*beat.halfArc()/3;i++){
            int a=((i+1)/2)*3*(i%2==0?1:-1);
            var end=eye.add(Vec3d.fromPolar(p.getPitch(),p.getYaw()+a).normalize().multiply(REACH));
            Vec3d stop=null;
            for(var enemy:targets){
                if(contacts.containsKey(enemy))continue;
                var box=enemy.getBoundingBox();
                if(!MeleeRay.mayHit(eye,end,box))continue;
                if(stop==null)stop=world.raycast(new RaycastContext(eye,end,RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE,p)).getPos();
                var point=box.contains(eye)?eye:box.raycast(eye,stop).orElse(null);
                if(point!=null)contacts.put(enemy,point);
            }
            if(contacts.size()==targets.size())break;
        }
        boolean landed=false;
        for(var entry:contacts.entrySet()){
            var e=entry.getKey();
            if(!e.isAlive() || !chain.matches(p))continue;
            if(!e.damage(p.getDamageSources().playerAttack(p),DAMAGE))continue;
            if(e.isAlive())ModEffects.addBleed(e,p);
            landed=true;
            var at=entry.getValue();
            cut(p,p,at,chain.stage);
            for(var viewer:PlayerLookup.tracking(p))if(viewer!=p)cut(viewer,p,at,chain.stage);
            world.spawnParticles(DROPS,at.x,at.y,at.z,finisher(chain.stage)?10:5,.15,.18,.15,.08);
        }
        if(landed){
            sound(p,ModSounds.BLADES_HIT,.73f,finisher(chain.stage)?.82f:chain.stage==2?1.2f:chain.stage==5?.94f:1.04f);
        }
    }
}
