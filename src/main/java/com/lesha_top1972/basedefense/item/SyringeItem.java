package com.lesha_top1972.basedefense.item;

import com.lesha_top1972.basedefense.effect.ModEffects;
import com.lesha_top1972.basedefense.skill.Skills;
import com.lesha_top1972.basedefense.skill.Spirit;
import com.lesha_top1972.basedefense.sound.ModSounds;
import com.lesha_top1972.basedefense.weapon.CleaverCombat;
import com.lesha_top1972.basedefense.weapon.KatanaCombat;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.stat.Stats;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A single-use stim. Vanilla's active-item tracker synchronizes the real use, not a cosmetic C2S packet. */
public final class SyringeItem extends Item {
    public static final int USE_TICKS = 80;
    public static final int COOLDOWN_TICKS = 600;
    public static final int SPEED_TICKS = 1800, REGEN_TICKS = 400, HUNGER_TICKS = 600;
    public static final float OVERDRIVE_COST = 10f;

    public enum Formula {
        ADRENALINE(5), NEUROSTIM(20), OVERDRIVE(50);
        public final int spirit;
        Formula(int spirit) { this.spirit = spirit; }
    }

    private final Formula formula;

    public SyringeItem(Formula formula) {
        super(new Settings().maxCount(16));
        this.formula = formula;
    }

    public Formula formula() { return formula; }

    public static boolean injecting(LivingEntity entity) {
        return entity.isUsingItem() && entity.getActiveItem().getItem() instanceof SyringeItem;
    }

    private static boolean allowed(PlayerEntity player) {
        return player.isAlive() && !player.isSpectator() && !player.isSleeping()
                && !player.isSwimming() && !player.isFallFlying()
                && !Skills.busy(player) && !ModEffects.isFrozen(player) && !ModEffects.isStunned(player)
                && !KatanaCombat.busy(player) && !CleaverCombat.busy(player);
    }

    @Override public int getMaxUseTime(ItemStack stack) { return USE_TICKS; }
    @Override public UseAction getUseAction(ItemStack stack) { return UseAction.NONE; }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        // Both hands participate in the animation. Do not start another action or use the offhand.
        if (hand != Hand.MAIN_HAND || player.isUsingItem() || !allowed(player)
                || player.getItemCooldownManager().isCoolingDown(this)) return TypedActionResult.fail(stack);
        if (player instanceof ServerPlayerEntity server && SyringeCooldowns.remaining(server, formula) > 0) {
            SyringeCooldowns.sync(server);
            return TypedActionResult.fail(stack);
        }
        player.setCurrentHand(hand);
        if (!world.isClient) sound(world, player, ModSounds.SYRINGE_READY, .65f);
        return TypedActionResult.consume(stack);
    }

    @Override
    public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
        if (!(user instanceof PlayerEntity player)) return;
        if (!allowed(player) || player.getActiveHand() != Hand.MAIN_HAND) {
            user.clearActiveItem();
            return;
        }
        if (!world.isClient) {
            if (remainingUseTicks == 48) sound(world, player, ModSounds.SYRINGE_CONTACT, .55f);
            if (remainingUseTicks == 42) sound(world, player, ModSounds.SYRINGE_PRESS, .55f);
            if (remainingUseTicks == 18) sound(world, player, ModSounds.SYRINGE_RELEASE, .55f);
        }
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        if (!(user instanceof ServerPlayerEntity player) || world.isClient || !allowed(player)
                || !player.isUsingItem() || player.getItemUseTimeLeft() > 0
                || player.getActiveHand() != Hand.MAIN_HAND || player.getActiveItem() != stack
                || player.getItemCooldownManager().isCoolingDown(this)
                || SyringeCooldowns.remaining(player, formula) > 0) return stack;

        // Commit once, before effects (including a possibly lethal health cost).
        SyringeCooldowns.start(player, this);
        player.incrementStat(Stats.USED.getOrCreateStat(this));
        if (!player.getAbilities().creativeMode) stack.decrement(1);

        switch (formula) {
            case ADRENALINE -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, SPEED_TICKS, 0));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, REGEN_TICKS, 0));
            }
            case NEUROSTIM -> { }
            case OVERDRIVE -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.HUNGER, HUNGER_TICKS, 0));
        }
        Spirit.add(player, formula.spirit);
        // HP expenditure, not incoming combat damage: armor, shields and vulnerability do not change it.
        if (formula == Formula.OVERDRIVE && !player.getAbilities().creativeMode) {
            float before = player.getHealth();
            if (before <= OVERDRIVE_COST) {
                // Use the ordinary server-player death path and attribute the lethal expenditure.
                var source = player.getDamageSources().magic();
                player.getDamageTracker().onDamage(source, before);
                player.setHealth(0f);
                player.onDeath(source);
            } else {
                player.setHealth(before - OVERDRIVE_COST);
            }
        }
        return stack;
    }

    private static void sound(World world, PlayerEntity player, SoundEvent sound, float volume) {
        world.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundCategory.PLAYERS,
                volume, 0.96f + world.random.nextFloat() * .08f);
    }

    @Override
    public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
        if (formula == Formula.ADRENALINE) {
            tooltip.add(Text.translatable("tooltip.basedefense.syringe.speed").formatted(Formatting.GREEN));
            tooltip.add(Text.translatable("tooltip.basedefense.syringe.regeneration").formatted(Formatting.GREEN));
        }
        tooltip.add(Text.translatable("tooltip.basedefense.syringe.spirit", formula.spirit).formatted(Formatting.AQUA));
        if (formula == Formula.OVERDRIVE) {
            tooltip.add(Text.translatable("tooltip.basedefense.syringe.hunger").formatted(Formatting.RED));
            tooltip.add(Text.translatable("tooltip.basedefense.syringe.health").formatted(Formatting.RED));
        }
        tooltip.add(Text.translatable("tooltip.basedefense.syringe.timing").formatted(Formatting.GRAY));
    }
}
