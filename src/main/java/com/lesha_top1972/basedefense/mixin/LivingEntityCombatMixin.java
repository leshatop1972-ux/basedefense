package com.lesha_top1972.basedefense.mixin;

import com.lesha_top1972.basedefense.combat.ShieldBlocker;
import com.lesha_top1972.basedefense.effect.ModEffects;
import com.lesha_top1972.basedefense.entity.enemy.nabat.NabatHooks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.registry.tag.DamageTypeTags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Бой:
 * <ul>
 *   <li>«Подлая крыса»: у атакующего с этим эффектом урон ×0.8;</li>
 *   <li>щиты: удар, принятый щитом, не обнуляется, а ослабляется на 85%; отбрасывания нет
 *       (в этот тик takeKnockback отменяется). Без повторного вызова damage — сложность
 *       мира не применяется дважды.</li>
 *   <li>катана: блок на ПКМ — удар спереди ослабляется на 65% (KatanaCombat.block), отброса нет.</li>
 * </ul>
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityCombatMixin implements ShieldBlocker {

    /** Доля урона, проходящая сквозь щит. */
    @Unique
    private static final float BASEDEFENSE$SHIELD_PASS = 0.15f;

    @Unique
    private long basedefense$shieldTick = -1;
    /** Пока true — текущий удар уже обработан нашим щитом, ванильная блокировка отключена. */
    @Unique
    private boolean basedefense$partial = false;

    @Shadow
    protected boolean dead;

    @Shadow
    public abstract boolean blockedByShield(DamageSource source);

    @Shadow
    protected abstract void damageShield(float amount);

    @Shadow
    protected abstract void takeShieldHit(LivingEntity attacker);

    @Override
    public boolean basedefense$blockedThisTick() {
        LivingEntity self = (LivingEntity) (Object) this;
        return this.basedefense$shieldTick == self.getWorld().getTime();
    }

    @ModifyVariable(method = "damage", at = @At("HEAD"), argsOnly = true)
    private float basedefense$modifyDamage(float amount, DamageSource source, float original) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!self.getWorld().isClient) {
            // ярость и кольца жадности (удар игрока по мобу)
            amount = com.lesha_top1972.basedefense.artifact.ArtifactPowers.modifyOutgoing(self, source, amount);
        }
        if (source.getAttacker() instanceof LivingEntity attacker && attacker.hasStatusEffect(ModEffects.SNEAKY_RAT)) {
            amount *= 0.8f;                                      // «Подлая крыса»: −20% урона
        }
        if (source.getAttacker() instanceof LivingEntity attacker) {
            amount *= com.lesha_top1972.basedefense.director.WaveManager.damageMul(attacker);   // усиление волн по акту
            // все мобы мода бьют на 25% слабее; не боссы (и не мелкие жуки,
            // им урон снижен в самом мобе) — ещё на 10%
            net.minecraft.util.Identifier type = net.minecraft.registry.Registries.ENTITY_TYPE.getId(attacker.getType());
            if (!(attacker instanceof net.minecraft.entity.player.PlayerEntity)
                    && com.lesha_top1972.basedefense.Basedefense.MOD_ID.equals(type.getNamespace())
                    && !type.getPath().equals("thunder_tiger")) {   // у тигра свои цифры урона
                amount *= 0.75f;
                String id = type.getPath();
                boolean boss = id.equals("tattered_lancer") || id.equals("bloodthirster") || id.equals("curb")
                        || id.equals("nabat");
                if (!boss && !id.equals("beetle_mite")) {
                    amount *= 0.9f;
                }
            }
        }
        if (!self.getWorld().isClient) {
            // навыки и эффекты: повышение/понижение урона, уязвимость, оглушение, стойка «Блок»
            amount = com.lesha_top1972.basedefense.skill.SkillHooks.modifyDamage(self, source, amount);
        }
        this.basedefense$partial = false;
        if (!self.getWorld().isClient && amount > 0 && self instanceof net.minecraft.entity.player.PlayerEntity player) {
            // катана: блок на ПКМ ослабляет удар спереди на 65%, без отброса
            float blocked = com.lesha_top1972.basedefense.weapon.KatanaCombat.block(player, source, amount);
            if (blocked >= 0f) {
                this.basedefense$shieldTick = self.getWorld().getTime();
                this.basedefense$partial = true;
                return blocked;
            }
        }
        if (self.getWorld().isClient || amount <= 0 || !this.blockedByShield(source)) {
            return amount;
        }
        // Щит: не обнуляет удар, а ослабляет на 85%.
        this.damageShield(amount);
        if (!source.isIn(DamageTypeTags.IS_PROJECTILE) && source.getSource() instanceof LivingEntity attacker) {
            this.takeShieldHit(attacker);
        }
        self.getWorld().sendEntityStatus(self, (byte) 29);       // звук и вид блока щитом
        this.basedefense$shieldTick = self.getWorld().getTime();
        this.basedefense$partial = true;
        return amount * BASEDEFENSE$SHIELD_PASS;
    }

    /** Здоровье до удара — чтобы знать, сколько урона прошло на самом деле (для «Шума» Набата). */
    @Unique
    private float basedefense$hpBefore;

    @Inject(method = "damage", at = @At("HEAD"))
    private void basedefense$rememberHp(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        this.basedefense$hpBefore = self.getHealth() + self.getAbsorptionAmount();
    }

    @Inject(method = "damage", at = @At("RETURN"))
    private void basedefense$endDamage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        this.basedefense$partial = false;
        LivingEntity self = (LivingEntity) (Object) this;
        if (!self.getWorld().isClient && cir.getReturnValueZ()) {
            float dealt = this.basedefense$hpBefore - (self.getHealth() + self.getAbsorptionAmount());
            if (dealt > 0) com.lesha_top1972.basedefense.skill.SkillBook.combat(self, source);
            NabatHooks.onDamaged(self, source, dealt);
            com.lesha_top1972.basedefense.artifact.ArtifactPowers.onAnyDamage(self, dealt);   // святой плащ
            com.lesha_top1972.basedefense.artifact.Artifacts.onDamaged(self, source, dealt);
        }
    }

    /** Моб, оглушённый амулетом памяти, не наносит урона. */
    @Inject(method = "damage", at = @At("HEAD"), cancellable = true)
    private void basedefense$stunnedAttacker(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!self.getWorld().isClient
                && (com.lesha_top1972.basedefense.artifact.ArtifactPowers.isStunned(source.getAttacker())
                || com.lesha_top1972.basedefense.skill.SkillHooks.attackerDazed(source.getAttacker()))) {
            cir.setReturnValue(false);
        }
    }

    /** Амулет чистоты II: на время способности негативные эффекты не накладываются. */
    @Inject(method = "canHaveStatusEffect", at = @At("HEAD"), cancellable = true)
    private void basedefense$purityImmune(net.minecraft.entity.effect.StatusEffectInstance effect,
                                         CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!self.getWorld().isClient
                && com.lesha_top1972.basedefense.artifact.ArtifactPowers.blocksEffect(self, effect)) {
            cir.setReturnValue(false);
        }
    }

    /** «Сдавливание»: лечение слабее (−30% за стак). */
    @ModifyVariable(method = "heal", at = @At("HEAD"), argsOnly = true)
    private float basedefense$modifyHeal(float amount) {
        LivingEntity self = (LivingEntity) (Object) this;
        return self.getWorld().isClient ? amount
                : com.lesha_top1972.basedefense.skill.SkillHooks.modifyHeal(self, amount);
    }

    /** Смерть слуги Набата выпускает душу «Реквиема». */
    @Inject(method = "onDeath", at = @At("HEAD"))
    private void basedefense$onDeath(DamageSource source, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!self.getWorld().isClient && !self.isRemoved() && !this.dead) {
            NabatHooks.onDeath(self, source);
        }
    }

    @Inject(method = "blockedByShield", at = @At("HEAD"), cancellable = true)
    private void basedefense$noDoubleBlock(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if (this.basedefense$partial) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "takeKnockback", at = @At("HEAD"), cancellable = true)
    private void basedefense$noShieldKnockback(double strength, double x, double z, CallbackInfo ci) {
        if (this.basedefense$partial || this.basedefense$blockedThisTick()) {
            ci.cancel();
        }
    }
}
