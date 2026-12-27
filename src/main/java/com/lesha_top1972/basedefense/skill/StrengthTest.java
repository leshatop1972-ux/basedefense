package com.lesha_top1972.basedefense.skill;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.sound.ModSounds;
import com.lesha_top1972.basedefense.weapon.BloodSwordCombat;
import com.lesha_top1972.basedefense.weapon.CleaverCombat;
import com.lesha_top1972.basedefense.weapon.CleaverItem;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.player.PlayerEntity;
import java.util.function.Predicate;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import static com.lesha_top1972.basedefense.skill.TestSequence.*;

/** One committed target. Every stride sweeps the entire player volume and checks the floor. */
public final class StrengthTest {
    public static final Identifier FX = new Identifier(Basedefense.MOD_ID, "strength_test_fx");
    private static final double[] ANGLE = {-16,44,-43,0,31};
    private static final UUID BRACE = UUID.fromString("663bfc96-6268-4f98-85fc-686f8fa91c48");
    private static Predicate<PlayerEntity> localBrace = player -> false;

    // Client state is supplied at client init. Never read the integrated server's ACTIVE map on the render thread.
    public static void setLocalBrace(Predicate<PlayerEntity> predicate) {
        localBrace = predicate;
    }

    public static boolean braced(LivingEntity entity) {
        if (!(entity instanceof PlayerEntity player)) return false;
        if (player instanceof ServerPlayerEntity) return Skills.isActive(player, Skill.STRENGTH_TEST);
        return localBrace.test(player);
    }

    // Never persist NoAI or noGravity on a mob. The hold exists only while its owner is casting.
    private static final Map<LivingEntity, UUID> HELD = new IdentityHashMap<>();

    public static boolean held(LivingEntity e) {
        return e.getWorld() instanceof ServerWorld && HELD.containsKey(e) && e.isAlive();
    }

    public static float scaleIncoming(LivingEntity victim, DamageSource source, float amount) {
        if (source.getAttacker() instanceof PlayerEntity player && held(victim)) {
            return TestSequence.playerDamage(amount, HELD.get(victim), player.getUuid());
        }
        return amount;
    }

    void bind(UUID owner) {
        HELD.put(target, owner);
        target.setVelocity(Vec3d.ZERO);
        target.velocityModified = true;
    }

    void unbind(UUID owner) {
        if (owner.equals(HELD.get(target))) HELD.remove(target);
    }

    public static final Identifier STRIDE = new Identifier(Basedefense.MOD_ID,"strength_stride");
    private record Pending(ServerWorld world,Vec3d end,int expires) {}
    private static final Map<ServerPlayerEntity,Pending> pending = new java.util.WeakHashMap<>();

    // On the server thread only. Ignore in-flight positions until the client catches up.
    public static boolean stale(ServerPlayerEntity p,net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket packet) {
        Pending last=pending.get(p);
        if (last==null) return false;
        if (p.age>=last.expires || last.world!=p.getServerWorld() || !p.isAlive()
                || last.end.squaredDistanceTo(p.getPos())>.04) {
            pending.remove(p);
            return false;
        }
        if (!packet.changesPosition()) return true;
        double x=packet.getX(p.getX()), z=packet.getZ(p.getZ());
        if (!Double.isFinite(x) || !Double.isFinite(z)) return false;
        if (Math.hypot(x-last.end.x,z-last.end.z)>.06) return true;
        pending.remove(p);
        return false;
    }

    private Vec3d start,delta;
    private int elapsed,duration,stage;
    boolean striking;
    private final SkillTimeline.Cursor contacts = TIMELINE.start();
    private int recoveryUntil = -1;
    private final LivingEntity target;
    private final ServerWorld world;
    private final Vec3d axis;
    private final ItemStack weapon;
    private final int slot;
    private final float power;
    private final boolean full;

    private StrengthTest(ServerPlayerEntity p, LivingEntity e) {
        target = e;
        world = p.getServerWorld();
        axis = flat(e.getPos().subtract(p.getPos()), p);
        weapon = p.getMainHandStack();
        slot = p.getInventory().selectedSlot;
        full = CleaverItem.rounds(weapon) == CleaverItem.MAX_ROUNDS;
        power = multiplier(CleaverCombat.inner(p), full);
        if (full) CleaverItem.setRounds(weapon, 0);
        var speed=p.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED);
        if (speed!=null) {
            speed.removeModifier(BRACE);
            speed.addTemporaryModifier(new net.minecraft.entity.attribute.EntityAttributeModifier(BRACE,
                    "basedefense:strength_test", -1, net.minecraft.entity.attribute.EntityAttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        sound(p, ModSounds.TEST_LOAD, full ? 1.05f : .85f, 1);
    }

    static void release(ServerPlayerEntity p) {
        pending.remove(p);
        var speed=p.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED);
        if (speed!=null) speed.removeModifier(BRACE);
    }

    private static Vec3d flat(Vec3d d, ServerPlayerEntity p) {
        return d.horizontalLengthSquared() < .001 ? Vec3d.fromPolar(0,p.getYaw())
                : new Vec3d(d.x,0,d.z).normalize();
    }

    private static boolean eligible(ServerPlayerEntity p, LivingEntity e) {
        return e != p && e.isAlive() && !e.isSpectator() && !e.isInvulnerable()
                && !BloodSwordCombat.excluded(p,e) && p.canSee(e);
    }

    private static boolean mobile(ServerPlayerEntity p) {
        return !p.hasVehicle() && !p.hasPassengers() && !p.isSleeping() && !p.isFallFlying()
                && !p.isSwimming() && !p.getAbilities().flying && !p.isInLava();
    }

    private static StrengthTest fail(ServerPlayerEntity p, String reason) {
        p.sendMessage(Text.translatable("skill.basedefense.strength_test."+reason),true);
        return null;
    }

    static StrengthTest start(ServerPlayerEntity p) {
        if (!CleaverCombat.holding(p)) return fail(p,"weapon");
        if (!CleaverCombat.canStartSkill(p) || !mobile(p) || !p.isOnGround() || p.isTouchingWater())
            return fail(p,"stance");
        if (Spirit.get(p) + Skill.STRENGTH_TEST.spiritOnUse < Spirit.DAZE_BELOW) return fail(p,"spirit");
        Vec3d eye = p.getEyePos(), aim = p.getRotationVector();
        LivingEntity selected = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity e : p.getServerWorld().getEntitiesByClass(LivingEntity.class,
                p.getBoundingBox().expand(8,2,8), x -> eligible(p,x))) {
            Vec3d offset = e.getBoundingBox().getCenter().subtract(eye);
            if (p.squaredDistanceTo(e)>64 || Math.abs(e.getY()-p.getY())>1.6) continue;
            boolean aimed = e.getBoundingBox().expand(.18).raycast(eye,eye.add(aim.multiply(9))).isPresent();
            double dot = offset.normalize().dotProduct(aim);
            if (!aimed && dot < .84) continue;
            double score = offset.length() + (aimed ? 0 : 10 + (1-dot)*24);
            if (score < best) { best=score; selected=e; }
        }
        if (selected == null) return fail(p,"target");
        if (held(selected)) {
            p.sendMessage(Text.literal("Этот противник уже захвачен другим игроком"),true);
            return null;
        }
        return new StrengthTest(p,selected);
    }

    boolean tick(ServerPlayerEntity p,int t) {
        if (world!=p.getServerWorld() || !mobile(p) || p.getInventory().selectedSlot!=slot
                || p.getMainHandStack()!=weapon || !CleaverCombat.holding(p)) return false;
        if (recoveryUntil>=0) return t<recoveryUntil;
        if (t>hit(4)) return true;
        LivingEntity e = target;
        if (e.getWorld()!=world || !eligible(p,e)
                || p.squaredDistanceTo(e)>100 || Math.abs(p.getY()-e.getY())>2) return false;
        if (t==20 || t==53 || t==75) {
            // Make space for the thrust without ever backing over a ledge.
            double distance = t==53 ? 4.9 : 3.65;
            double back = Math.min(t==53 ? 3.1 : 1.9, distance + e.getWidth()*.5 - p.distanceTo(e));
            if (back>.15) begin(p,flat(e.getPos().subtract(p.getPos()),p).multiply(-back),-1);
            if (t!=20) sound(p,ModSounds.CLEAVER_IGNITE,.64f,t==53?.86f:1.15f);
        }
        for (int i=0;i<COUNT;i++) {
            if (t==launch(i)) {
                Vec3d facing = axis.rotateY((float)Math.toRadians(ANGLE[i]));
                Vec3d desired = e.getPos().subtract(facing.multiply(1.42+e.getWidth()*.5));
                Vec3d diff = desired.subtract(p.getPos());
                begin(p,new Vec3d(diff.x,0,diff.z),i);
                sound(p, i==3 ? ModSounds.TEST_DRIVE : ModSounds.TEST_CUT,
                        i==1 || i==2 ? .72f : .94f, switch(i){case 1->1.26f;case 2->1.09f;case 4->.82f;default->1f;});
            }
        }
        if (elapsed<duration) advance(p,e);
        int i=contacts.poll(t);
        if (i>=0) {
            if (!inReach(p,e,3.65)) return false;
            Vec3d center = e.getBoundingBox().getCenter();
            if (i==0) {
                for (LivingEntity other : world.getEntitiesByClass(LivingEntity.class,
                        Box.of(center,6,4,6), x -> x!=e && eligible(p,x))) {
                    if (other.getBoundingBox().getCenter().squaredDistanceTo(center)<=9 && inReach(p,other,4.6))
                        strike(p,other,i);
                }
            }
            boolean landed = strike(p,e,i);
            if (landed) {
                mark(p,p.getPos().add(0,1,0),center,i+5);
                sound(p,i==4 ? ModSounds.TEST_BREAK : ModSounds.CLEAVER_HIT,
                        i==4 ? 1 : .55f, i==3 ? .76f : 1.1f);
            }
            // Complete the follow-through even when the first cut kills the target.
            if (!e.isAlive() && i!=4) recoveryUntil=t+4;
        }
        return true;
    }

    private boolean inReach(ServerPlayerEntity p,LivingEntity e,double reach) {
        return p.distanceTo(e) <= reach + e.getWidth()*.5 && p.canSee(e);
    }

    private boolean strike(ServerPlayerEntity p,LivingEntity e,int i) {
        striking=true;
        try {
            return applyHit(p,e,i);
        } finally {
            striking=false;
        }
    }

    private boolean applyHit(ServerPlayerEntity p,LivingEntity e,int i) {
        e.timeUntilRegen=0;
        if (!e.damage(world.getDamageSources().playerAttack(p),damage(i,power))) return false;
        if (e.isAlive()) {
            if (i==0) SkillEffects.igniteTremor(e);
            if (i==3) SkillEffects.addTremor(e,STACKS);
            if (i==4) {
                SkillEffects.provokeTremor(e,p,STACKS);
                if (e.isAlive()) SkillEffects.add(e,SkillEffects.VULNERABLE,2);
            }
        }
        return true;
    }

    private void begin(ServerPlayerEntity p,Vec3d step,int index) {
        start=p.getPos();
        delta=step.length()>7.6 ? step.normalize().multiply(7.6) : step;
        stage=index;
        elapsed=0;
        duration=index<0 ? 5 : hit(index)-launch(index);
    }

    private void advance(ServerPlayerEntity p,LivingEntity e) {
        Vec3d from=p.getPos();
        Vec3d next=start.add(delta.multiply(progress(elapsed++,duration)));
        Vec3d step=new Vec3d(next.x-from.x,0,next.z-from.z);
        if (p.isTouchingWater() || Math.abs(from.y-start.y)>.06 || step.length()>delta.length()*.50+.01) {
            duration=0;
            return;
        }
        Vec3d to=CounterStep.sweep(world,p,from,step);
        if (to.squaredDistanceTo(next)>.004) duration=0;
        if (to.squaredDistanceTo(from)>1e-8) p.move(net.minecraft.entity.MovementType.SELF,to.subtract(from));
        Vec3d end=p.getPos();
        Vec3d d=e.getPos().subtract(end);
        float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        p.setYaw(p.getYaw()+MathHelper.wrapDegrees(yaw-p.getYaw()));
        double aimY=e.getY()+e.getHeight()*.62;
        float pitch=(float)Math.toDegrees(Math.atan2(p.getEyeY()-.25-aimY,d.horizontalLength()));
        p.setPitch(p.getPitch()+MathHelper.clamp(MathHelper.clamp(pitch,-18,24)-p.getPitch(),-8,8));
        p.setHeadYaw(p.getYaw());
        syncStride(p);
        if (from.distanceTo(end)>.025) mark(p,from.add(0,.92,0),end.add(0,.92,0),stage);
    }

    static void syncStride(ServerPlayerEntity p) {
        Vec3d end=p.getPos();
        var world=p.getServerWorld();
        p.networkHandler.syncWithPlayerPosition();
        pending.put(p,new Pending(world,end,p.age+12));
        var buf=PacketByteBufs.create();
        buf.writeInt(p.getId());
        buf.writeDouble(end.x); buf.writeDouble(end.y); buf.writeDouble(end.z);
        buf.writeFloat(p.getYaw()); buf.writeFloat(p.getPitch());
        ServerPlayNetworking.send(p,STRIDE,buf);
    }

    private void sound(ServerPlayerEntity p, SoundEvent sound, float volume, float pitch) {
        world.playSound(null,p.getX(),p.getY(),p.getZ(),sound,SoundCategory.PLAYERS,volume,pitch);
    }

    private void mark(ServerPlayerEntity p,Vec3d from,Vec3d to,int stage) {
        var viewers=new ArrayList<>(PlayerLookup.tracking(p));
        viewers.add(p);
        for (ServerPlayerEntity viewer:viewers) {
            var buf=PacketByteBufs.create();
            buf.writeInt(stage);
            buf.writeBoolean(full);
            for (Vec3d v:new Vec3d[]{from,to}) {
                buf.writeDouble(v.x); buf.writeDouble(v.y); buf.writeDouble(v.z);
            }
            ServerPlayNetworking.send(viewer,FX,buf);
        }
    }
}
