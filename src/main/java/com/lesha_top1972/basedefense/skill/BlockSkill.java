package com.lesha_top1972.basedefense.skill;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import org.joml.Vector3f;

/**
 * «Блок»: пока идёт стойка (до 4 с) входящий урон −60% (кроме падения, голода и подобного); приняв удар, стойка сбрасывается.
 * Каждый приём удара: ударившему +3 Дрожи, игроку +5 СД, звук и жёлтые искры.
 */
final class BlockSkill {

    /** Доля урона, что проходит: −60%. */
    static final float PASS = 0.4f;
    static final int TREMOR = 3;
    static final int SPIRIT = 5;
    /** Не чаще раза в 8 тиков (один взмах мог бы засчитаться дважды). */
    static final int DEBOUNCE = 8;

    private static final DustParticleEffect GOLD = new DustParticleEffect(new Vector3f(0.93f, 0.76f, 0.23f), 1.0f);

    private BlockSkill() {
    }

    static float onHit(ServerPlayerEntity victim, Skills.Active a, DamageSource source, float amount) {
        if (amount <= 0 || source.isIn(DamageTypeTags.BYPASSES_ARMOR) || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return amount;
        }
        int now = victim.getServer().getTicks();
        if (now - a.lastHit >= DEBOUNCE) {
            a.lastHit = now;
            if (source.getAttacker() instanceof LivingEntity attacker && attacker != victim) {
                SkillEffects.addTremor(attacker, TREMOR);
            }
            Spirit.add(victim, SPIRIT);
            ServerWorld w = victim.getServerWorld();
            w.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.ITEM_SHIELD_BLOCK,
                    SoundCategory.PLAYERS, 1.0f, 0.75f);
            w.spawnParticles(GOLD, victim.getX(), victim.getBodyY(0.7), victim.getZ(), 14, 0.35, 0.3, 0.35, 0.05);
            w.spawnParticles(ParticleTypes.CRIT, victim.getX(), victim.getBodyY(0.7), victim.getZ(), 6, 0.3, 0.3, 0.3, 0.3);
            Skills.sendHit(victim);
            Skills.dropSoon(victim.getServer(), a);              // принял удар — стойка сбрасывается
        }
        return amount * PASS;
    }
}
