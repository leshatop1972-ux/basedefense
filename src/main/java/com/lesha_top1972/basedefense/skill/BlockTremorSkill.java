package com.lesha_top1972.basedefense.skill;

import com.lesha_top1972.basedefense.fx.Shake;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;

/**
 * «Блок‑Тремор»: стойка до 4 с (урон не снижается). Удар по игроку запускает контратаку кулаком (36 тиков):
 * реакция 0–2, замах 2–14, разгон и удар (урон в {@link SkillTimeline#COUNTER}), возвращение к 36‑му. После контратаки стойка сбрасывается.
 * Контратака: 10 урона, 6 Тремора, «Провокация тремора» (сработает, если на цели набралось ≥10).
 * Во время контратаки новые не запускаются. Если удар принят, а достать обидчика нельзя, стойка тоже сбрасывается.
 */
final class BlockTremorSkill {

    static final float DAMAGE = 10f;
    static final int TREMOR = 6;
    /** Контратака начинается, только если ударивший не дальше этого (блоков). */
    static final double START_REACH = 4.5;
    /** …и кулак достаёт цель, если она не дальше этого к моменту удара. */
    static final double HIT_REACH = 5.5;

    private BlockTremorSkill() {
    }

    static void onHit(ServerPlayerEntity victim, Skills.Active a, DamageSource source, float amount) {
        if (a.counterStart >= 0 || amount <= 0 || source.isIn(DamageTypeTags.BYPASSES_ARMOR)
                || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        if (!(source.getAttacker() instanceof LivingEntity attacker) || attacker == victim
                || victim.squaredDistanceTo(attacker) > START_REACH * START_REACH) {
            Skills.dropSoon(victim.getServer(), a);           // удар принят, контратаки не будет
            return;
        }
        a.counterStart = victim.getServer().getTicks();
        a.contacts = SkillTimeline.COUNTER.start();
        a.counterTarget = attacker.getUuid();
        if (victim.isOnGround()) a.counterFloor = victim.getY();
        // ударили сзади или сбоку — разворачиваемся к обидчику
        double dx = attacker.getX() - victim.getX();
        double dz = attacker.getZ() - victim.getZ();
        float want = (float) (MathHelper.atan2(dz, dx) * 180.0 / Math.PI) - 90f;
        if (Math.abs(MathHelper.wrapDegrees(want - victim.getYaw())) > 70f) {
            victim.networkHandler.requestTeleport(victim.getX(), victim.getY(), victim.getZ(), want, victim.getPitch());
        }
        victim.getServerWorld().playSound(null, victim.getX(), victim.getY(), victim.getZ(),
                SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, SoundCategory.PLAYERS, 0.8f, 0.8f);
        Skills.sendPhase(victim, 1);
    }

    /** Кулак попал (вызывается на отметке контакта контратаки). */
    static void strike(ServerPlayerEntity p, Skills.Active a) {
        ServerWorld w = p.getServerWorld();
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG,
                SoundCategory.PLAYERS, 1.0f, 0.8f);
        Entity e = a.counterTarget == null ? null : w.getEntity(a.counterTarget);
        if (!(e instanceof LivingEntity target) || !target.isAlive() || !p.canSee(target) || p.squaredDistanceTo(target) > HIT_REACH * HIT_REACH) {
            return;                                           // цель ушла или умерла — кулак бьёт воздух
        }
        if (target.damage(p.getDamageSources().playerAttack(p), DAMAGE)) {
            Skills.sendPhase(p, 2);
            // Spray from the near face, away from the fist, instead of hiding the sparks inside the mob.
            var direction = target.getPos().subtract(p.getPos()).multiply(1,0,1).normalize();
            var contact = target.getPos().subtract(direction.multiply(target.getWidth()*.48));
            for (int i=-2; i<=2; i++) {
                double lateral = i*.095;
                w.spawnParticles(ParticleTypes.CRIT, contact.x, target.getBodyY(.68), contact.z,
                        0, direction.x*.18-direction.z*lateral, .16-.055*Math.abs(i),
                        direction.z*.18+direction.x*lateral, 1);
            }
            w.spawnParticles(ParticleTypes.CRIT, target.getX(), target.getBodyY(0.64), target.getZ(),
                    4, 0.17, 0.14, 0.17, 0.13);
            Shake.send(w, p.getPos(), 8.0, 0.22f, 4);
        }
        if (!target.isAlive()) {
            return;
        }
        target.takeKnockback(0.4, p.getX() - target.getX(), p.getZ() - target.getZ());
        SkillEffects.addTremor(target, TREMOR);
        SkillEffects.provokeTremor(target, p);
    }
}
