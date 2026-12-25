package com.lesha_top1972.basedefense.skill;

import com.lesha_top1972.basedefense.fx.Shake;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector3f;

/**
 * «Блок‑Тремор»: стойка до 4 с (урон не снижается). Удар по игроку запускает контратаку кулаком (30 тиков):
 * реакция 0–2, замах 2–8, разгон и удар (урон в {@link #HIT_TICK}), возвращение к 30‑му. После контратаки стойка сбрасывается.
 * Контратака: 10 урона, 6 Тремора, «Провокация тремора» (сработает, если на цели набралось ≥10).
 * Во время контратаки новые не запускаются. Если удар принят, а достать обидчика нельзя, стойка тоже сбрасывается.
 */
final class BlockTremorSkill {

    static final float DAMAGE = 10f;
    static final int TREMOR = 6;
    static final int COUNTER_TICKS = 30;
    /** На каком тике контратаки кулак попадает: замах 2–8, разгон 8.6–11.5, попадание на 11‑м (0.55 с). */
    static final int HIT_TICK = 11;
    /** Контратака начинается, только если ударивший не дальше этого (блоков). */
    static final double START_REACH = 4.5;
    /** …и кулак достаёт цель, если она не дальше этого к моменту удара. */
    static final double HIT_REACH = 5.5;

    private static final DustParticleEffect RED = new DustParticleEffect(new Vector3f(0.85f, 0.12f, 0.15f), 1.0f);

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
        a.counterHit = false;
        a.counterTarget = attacker.getUuid();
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

    /** Кулак попал (вызывается на тике HIT_TICK контратаки). */
    static void strike(ServerPlayerEntity p, Skills.Active a) {
        ServerWorld w = p.getServerWorld();
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG,
                SoundCategory.PLAYERS, 1.0f, 0.8f);
        Entity e = a.counterTarget == null ? null : w.getEntity(a.counterTarget);
        if (!(e instanceof LivingEntity target) || !target.isAlive() || p.squaredDistanceTo(target) > HIT_REACH * HIT_REACH) {
            return;                                           // цель ушла или умерла — кулак бьёт воздух
        }
        if (target.damage(p.getDamageSources().playerAttack(p), DAMAGE)) {
            Skills.sendPhase(p, 2);
            // Bridge long-range hits visually without moving either hitbox.
            double dx = target.getX()-p.getX(), dz = target.getZ()-p.getZ();
            double distance = Math.sqrt(dx*dx+dz*dz);
            if (distance > 1.6) {
                double from = p.getBodyY(.72);
                double dy = target.getBodyY(.6)-from;
                for (double r=1.05; r<distance; r+=.24) {
                    double u=r/distance;
                    w.spawnParticles(RED,p.getX()+dx*u,from+dy*u+.12*Math.sin(u*Math.PI),
                            p.getZ()+dz*u,1,.025,.025,.025,0);
                }
            }
            Shake.send(w, p.getPos(), 10.0, 0.3f, 5);
        }
        w.spawnParticles(RED, target.getX(), target.getBodyY(0.6), target.getZ(), 16, 0.3, 0.3, 0.3, 0.08);
        w.spawnParticles(ParticleTypes.CRIT, target.getX(), target.getBodyY(0.6), target.getZ(), 8, 0.3, 0.3, 0.3, 0.3);
        if (!target.isAlive()) {
            return;
        }
        target.takeKnockback(0.4, p.getX() - target.getX(), p.getZ() - target.getZ());
        SkillEffects.addTremor(target, TREMOR);
        SkillEffects.provokeTremor(target, p);
    }
}
