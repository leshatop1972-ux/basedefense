package com.lesha_top1972.basedefense.skill;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.effect.MarkerEffect;
import com.lesha_top1972.basedefense.fx.Shake;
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
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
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
    /**
     * Тремор-ожог: сам ничего не делает; когда срабатывает «Провокация тремора», наносит доп. урон, равный числу
     * стаков, и не расходуется. Стаков может быть сколько угодно. Появляется от «Зажигания тремора».
     * (Сам «Тремор» — старый эффект тигра ModEffects.TREMOR, здесь он копится без потолка.)
     */
    public static final StatusEffect TREMOR_BURN = reg("tremor_burn",
            new MarkerEffect(StatusEffectCategory.HARMFUL, 0xE0702A));

    /** Сколько Тремора тратит и вешает «Провокация тремора». */
    public static final int PROVOKE_COST = 10;

    private SkillEffects() {
    }

    /** Эффект по id (для команд проверки). */
    public static StatusEffect byId(String id) {
        return switch (id) {
            case "damage_up" -> DAMAGE_UP;
            case "oppression" -> OPPRESSION;
            case "damage_down" -> DAMAGE_DOWN;
            case "rush" -> RUSH;
            case "binding" -> BINDING;
            case "daze" -> DAZE;
            case "vulnerable" -> VULNERABLE;
            case "tremor" -> ModEffects.TREMOR;
            case "tremor_burn" -> TREMOR_BURN;
            default -> null;
        };
    }

    public static final String[] IDS = {"damage_up", "oppression", "damage_down", "rush", "binding", "daze",
            "vulnerable", "tremor", "tremor_burn"};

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

    /** Добавить n стаков без потолка; время эффекта — снова 25 с. */
    public static void addUncapped(LivingEntity e, StatusEffect effect, int n) {
        int stacks = stacks(e, effect) + n;
        if (stacks <= 0) {
            e.removeStatusEffect(effect);
            return;
        }
        e.removeStatusEffect(effect);
        e.addStatusEffect(new StatusEffectInstance(effect, DURATION, stacks - 1, false, false, true));
    }

    /** Тремор без потолка (у босса‑тигра он ограничен 10 — это его правило, не наше). 25 с. */
    public static void addTremor(LivingEntity e, int n) {
        addUncapped(e, ModEffects.TREMOR, n);
    }

    /**
     * Зажигание тремора (мгновенный эффект): весь Тремор цели превращается в Тремор‑ожог.
     * @return сколько стаков превращено (0 — у цели не было Тремора)
     */
    public static int igniteTremor(LivingEntity target) {
        int t = tremorOf(target);
        if (t <= 0) {
            return 0;
        }
        target.removeStatusEffect(ModEffects.TREMOR);
        addUncapped(target, TREMOR_BURN, t);
        if (target.getWorld() instanceof ServerWorld sw) {
            sw.spawnParticles(ParticleTypes.FLAME, target.getX(), target.getBodyY(0.5), target.getZ(),
                    8 + Math.min(t, 20), 0.3, 0.4, 0.3, 0.03);
        }
        return t;
    }

    /**
     * Провокация тремора (мгновенный эффект): если у цели ≥10 Тремора — тратит 10, наносит доп. урон,
     * равный числу стаков Тремора‑ожога (он не расходуется), и оглушает цель на 5 с.
     * @return сработала ли провокация
     */
    public static boolean provokeTremor(LivingEntity target, LivingEntity source) {
        int t = tremorOf(target);
        if (t < PROVOKE_COST || !target.isAlive()) {
            return false;
        }
        addUncapped(target, ModEffects.TREMOR, -PROVOKE_COST);
        int burn = stacks(target, TREMOR_BURN);
        if (target.getWorld() instanceof ServerWorld sw) {
            double x = target.getX();
            double y = target.getY();
            double z = target.getZ();
            // громко: раскат, удар по наковальне и звуковой хлопок
            sw.playSound(null, x, y, z, SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 1.6f, 0.9f);
            sw.playSound(null, x, y, z, SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 1.4f, 0.55f);
            sw.playSound(null, x, y, z, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 1.2f, 1.5f);
            sw.playSound(null, x, y, z, SoundEvents.ENTITY_IRON_GOLEM_DAMAGE, SoundCategory.PLAYERS, 1.2f, 0.5f);
            Shake.send(sw, target.getPos(), 18.0, 0.65f, 12);
            Skills.sendProvoke(sw, target, burn);              // кольца, столб света, трещины, пыль — рисует клиент
        }
        if (burn > 0) {
            target.timeUntilRegen = 0;                     // доп. урон проходит сквозь «кадры неуязвимости»
            target.damage(target.getDamageSources().indirectMagic(source, source), burn);
        }
        if (target.isAlive()) {
            add(target, DAZE, 1, Spirit.DAZE_TICKS);
        }
        return true;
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
