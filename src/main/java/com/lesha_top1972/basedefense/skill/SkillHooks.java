package com.lesha_top1972.basedefense.skill;

import com.lesha_top1972.basedefense.entity.enemy.thunder_tiger.ThunderTigerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.network.ServerPlayerEntity;

/** Места, где эффекты и навыки вмешиваются в урон и лечение (вызываются из LivingEntityCombatMixin, только сервер). */
public final class SkillHooks {

    /** +10% урона за стак, −10% за стак «Понижения»; +10% получаемого за стак «Уязвимости», +50% при оглушении. */
    private static final float STEP = 0.10f;
    private static final float DAZE_EXTRA = 0.50f;
    /** Сдавливание: лечение −30% за стак. */
    private static final float OPPRESSION_HEAL = 0.30f;

    private SkillHooks() {
    }

    public static float modifyDamage(LivingEntity victim, DamageSource source, float amount) {
        if (amount <= 0f) {
            return amount;
        }
        if(source.isOf(com.lesha_top1972.basedefense.effect.ModEffects.BLEED_DAMAGE_TYPE))return amount;
        // The tiger needs the reduced value before it checks its phase and lethal thresholds.
        if (!(victim instanceof ThunderTigerEntity)) amount = StrengthTest.scaleIncoming(victim, source, amount);
        if (source.getAttacker() instanceof LivingEntity attacker) {
            float k = 1f + STEP * SkillEffects.stacks(attacker, SkillEffects.DAMAGE_UP)
                    - STEP * SkillEffects.stacks(attacker, SkillEffects.DAMAGE_DOWN);
            amount *= Math.max(0f, k);
        }
        float taken = 1f + STEP * SkillEffects.stacks(victim, SkillEffects.VULNERABLE)
                + (SkillEffects.isDazed(victim) ? DAZE_EXTRA : 0f);
        amount *= taken;
        if (victim instanceof ServerPlayerEntity sp) {
            Skills.Active a = Skills.active(sp);
            if (a != null && a.skill == Skill.BLOCK) {
                amount = BlockSkill.onHit(sp, a, source, amount);
            } else if (a != null && a.skill == Skill.BLOCK_TREMOR) {
                BlockTremorSkill.onHit(sp, a, source, amount);       // урон не снижает, но запускает контратаку
            }
        }
        return amount;
    }

    public static float modifyHeal(LivingEntity e, float amount) {
        int s = SkillEffects.stacks(e, SkillEffects.OPPRESSION);
        return s > 0 ? amount * Math.max(0f, 1f - OPPRESSION_HEAL * s) : amount;
    }

    /** Оглушение запрещает урон, кроме самого попадания уже начатой устойчивой серии. */
    public static boolean attackerDazed(Entity attacker) {
        if (!(attacker instanceof LivingEntity le) || !SkillEffects.isDazed(le)) return false;
        // Only the committed strike and its tremor burst can resolve through a new daze.
        Skills.Active cast = Skills.active(attacker);
        if (cast == null) return true;
        if (cast.blood != null) return !cast.blood.striking;
        if (cast.hands != null) return !cast.hands.striking;
        if (cast.storm != null) return !cast.storm.striking;
        if (cast.ring != null) return !cast.ring.striking;
        if (cast.slice != null) return !cast.slice.striking;
        return cast.test == null || !cast.test.striking;
    }
}
