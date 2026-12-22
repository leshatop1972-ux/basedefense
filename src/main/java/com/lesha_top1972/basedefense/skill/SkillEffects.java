package com.lesha_top1972.basedefense.skill;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.effect.ModEffects;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

/**
 * Обычные эффекты системы навыков (по 25 с, копятся стаками: стак = уровень + 1).
 * Повышение/понижение урона и уязвимость действуют в {@link SkillHooks}, остальные — атрибутами и тиками.
 * «Оглушение» здесь — НОВОЕ (id daze); старое «Оглушение» Бордюра (ModEffects.STUN) осталось как было.
 */
public final class SkillEffects {

    public static final int DURATION = 500;
    public static final int MAX_STACKS = 10;

    /** +10% наносимого урона за стак. */
    public static final StatusEffect DAMAGE_UP = reg("damage_up", new Fx(StatusEffectCategory.BENEFICIAL, 0xE0553A));
    /** Скорость −15%, быстрее голод, лечение −30% (за стак). Лёгкая тёмная дымка на экране. */
    public static final StatusEffect OPPRESSION = reg("oppression", new Fx(StatusEffectCategory.HARMFUL, 0x5A3F6E)
            .speed("6c1d4f0a-2b7e-4c55-9a31-0e8f7d3b5a11", -0.15).hunger());
    /** −10% наносимого урона за стак. */
    public static final StatusEffect DAMAGE_DOWN = reg("damage_down", new Fx(StatusEffectCategory.HARMFUL, 0x6A7A8C));
    /** Скорость +10% за стак. */
    public static final StatusEffect RUSH = reg("rush", new Fx(StatusEffectCategory.BENEFICIAL, 0x5CC8E8)
            .speed("1a9c3e77-5d02-4f8b-b6a4-93c0e2d71f08", 0.10));
    /** Скорость −10% за стак. */
    public static final StatusEffect BINDING = reg("binding", new Fx(StatusEffectCategory.HARMFUL, 0x8A8A5A)
            .speed("e07b52d4-91c3-4a6e-8f10-4b2a6c9d3e57", -0.10));
    /** Оглушение: 5 с нельзя двигаться и действовать, +50% получаемого урона, экран размыт. */
    public static final StatusEffect DAZE = reg("daze", new Fx(StatusEffectCategory.HARMFUL, 0xC9B458)
            .speed("52f8a1c6-7e0d-4b39-a5c2-d1e4b8076a93", -1.0).sparks());
    /** +10% получаемого урона за стак. */
    public static final StatusEffect VULNERABLE = reg("vulnerable", new Fx(StatusEffectCategory.HARMFUL, 0xB03A5A));

    private SkillEffects() {
    }

    private static StatusEffect reg(String id, StatusEffect e) {
        return Registry.register(Registries.STATUS_EFFECT, new Identifier(Basedefense.MOD_ID, id), e);
    }

    /** Вызывается из Basedefense.onInitialize, чтобы эффекты точно зарегистрировались. */
    public static void init() {
    }

    // ------------------------------------------------------------------ помощники

    /** Сколько стаков эффекта на сущности (0 — нет). */
    public static int stacks(LivingEntity e, StatusEffect effect) {
        StatusEffectInstance cur = e.getStatusEffect(effect);
        return cur == null ? 0 : cur.getAmplifier() + 1;
    }

    /** Добавить n стаков (потолок {@link #MAX_STACKS}); время эффекта — снова 25 с. */
    public static void add(LivingEntity e, StatusEffect effect, int n) {
        add(e, effect, n, DURATION);
    }

    public static void add(LivingEntity e, StatusEffect effect, int n, int duration) {
        int stacks = Math.min(MAX_STACKS, stacks(e, effect) + n);
        if (stacks <= 0) {
            return;
        }
        e.removeStatusEffect(effect);
        e.addStatusEffect(new StatusEffectInstance(effect, duration, stacks - 1, false, false, true));
    }

    /**
     * Держать 1 стак на время (для постоянных эффектов Силы духа): если эффекта нет — вешает 3 с,
     * если подходит к концу — продлевает; чужие стаки не трогает.
     */
    public static void hold(LivingEntity e, StatusEffect effect) {
        StatusEffectInstance cur = e.getStatusEffect(effect);
        if (cur == null) {
            e.addStatusEffect(new StatusEffectInstance(effect, 60, 0, false, false, true));
        } else if (cur.getDuration() < 40) {
            e.removeStatusEffect(effect);
            e.addStatusEffect(new StatusEffectInstance(effect, 60, cur.getAmplifier(), false, false, true));
        }
    }

    /** Дрожь без потолка (у боссов «Дрожь» ограничена 10 — это их правило, не наше). 25 с. */
    public static void addTremor(LivingEntity e, int n) {
        StatusEffectInstance cur = e.getStatusEffect(ModEffects.TREMOR);
        int stacks = (cur == null ? 0 : cur.getAmplifier() + 1) + n;
        if (stacks <= 0) {
            return;
        }
        e.removeStatusEffect(ModEffects.TREMOR);
        e.addStatusEffect(new StatusEffectInstance(ModEffects.TREMOR, DURATION, stacks - 1, false, false, true));
    }

    public static int tremorOf(LivingEntity e) {
        return stacks(e, ModEffects.TREMOR);
    }

    public static boolean isDazed(LivingEntity e) {
        return e != null && e.hasStatusEffect(DAZE);
    }

    // ------------------------------------------------------------------ сам эффект

    /** Эффект с атрибутом скорости (на стак), голодом и искрами над головой. */
    private static final class Fx extends StatusEffect {
        private boolean hunger;
        private boolean sparks;

        Fx(StatusEffectCategory category, int color) {
            super(category, color);
        }

        Fx speed(String uuid, double amount) {
            this.addAttributeModifier(EntityAttributes.GENERIC_MOVEMENT_SPEED, uuid, amount,
                    EntityAttributeModifier.Operation.MULTIPLY_TOTAL);
            return this;
        }

        Fx hunger() {
            this.hunger = true;
            return this;
        }

        Fx sparks() {
            this.sparks = true;
            return this;
        }

        /** Стаки складываются, но скорость не уходит ниже нуля. */
        @Override
        public double adjustModifierAmount(int amplifier, EntityAttributeModifier modifier) {
            return Math.max(-1.0, modifier.getValue() * (amplifier + 1));
        }

        @Override
        public boolean canApplyUpdateEffect(int duration, int amplifier) {
            return (hunger && duration % 20 == 0) || (sparks && duration % 5 == 0);
        }

        @Override
        public void applyUpdateEffect(LivingEntity entity, int amplifier) {
            if (hunger && entity instanceof PlayerEntity p && !p.getWorld().isClient) {
                p.addExhaustion(0.15f * (amplifier + 1));       // примерно как бег, на каждый стак
            }
            if (sparks && entity.getWorld() instanceof ServerWorld sw) {
                double a = entity.age * 0.6;
                sw.spawnParticles(ParticleTypes.CRIT, entity.getX() + Math.cos(a) * 0.45,
                        entity.getY() + entity.getHeight() + 0.25, entity.getZ() + Math.sin(a) * 0.45, 1, 0, 0, 0, 0);
            }
        }
    }
}
