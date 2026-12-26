package com.lesha_top1972.basedefense.chemistry;

import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** A short manual pumping action. Gas vents and the atmosphere are renewable at this phase. */
final class GasSamplerItem extends Item {
    private record Target(ChemistrySamples.SampleItem sample, BlockPos pos) {}
    // Server-only transient state. Cancelling the use releases it, and disconnected players are not retained.
    private final Map<ServerPlayerEntity, Target> active = new WeakHashMap<>();
    GasSamplerItem(Settings settings) { super(settings); }
    @Override public int getMaxUseTime(ItemStack stack) { return 24; }
    @Override public UseAction getUseAction(ItemStack stack) { return UseAction.BRUSH; }
    @Override public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
        tooltip.add(Text.translatable("tooltip.basedefense.chemistry.gas_sampler").formatted(Formatting.GRAY));
    }

    private static Target gasAtAim(World world, PlayerEntity player) {
        var hit = raycast(world, player, RaycastContext.FluidHandling.ANY);
        String source = hit.getType() == HitResult.Type.BLOCK ? Chemistry.sourceId(world, hit.getBlockPos()) : null;
        if (hit.getType() == HitResult.Type.MISS && world.getRegistryKey().equals(World.OVERWORLD)
                && !player.isSubmergedInWater() && !player.isInLava()) source = "atmospheric_air";
        ChemistrySamples.SampleItem sample = source == null ? null : ChemistrySamples.get(source);
        return sample != null && sample.phase() == ChemistrySamples.Phase.GAS
                ? new Target(sample, hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos().toImmutable() : null) : null;
    }

    private ActionResult begin(World world, PlayerEntity user, Hand hand) {
        if (user == null || user.isSpectator()) return ActionResult.PASS;
        Target target = gasAtAim(world, user);
        if (target == null) return ActionResult.PASS;
        if (user.getItemCooldownManager().isCoolingDown(this)) return ActionResult.FAIL;
        if (user instanceof ServerPlayerEntity player) {
            if (ChemistrySamples.findContainer(player, ChemistrySamples.CYLINDER).isEmpty()) {
                ChemistrySamples.notifyMissing(player, ChemistrySamples.CYLINDER);
                return ActionResult.FAIL;
            }
            active.put(player, target);
            player.sendMessage(Text.translatable("message.basedefense.chemistry.pumping"), true);
        }
        user.setCurrentHand(hand);
        return ActionResult.CONSUME;
    }

    @Override public ActionResult useOnBlock(ItemUsageContext context) {
        return begin(context.getWorld(), context.getPlayer(), context.getHand());
    }
    @Override public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        return new TypedActionResult<>(begin(world, user, hand), user.getStackInHand(hand));
    }

    @Override public void onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
        if (user instanceof ServerPlayerEntity player) active.remove(player);
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        if (!(user instanceof ServerPlayerEntity player)) return stack;
        Target started = active.remove(player);
        Target current = gasAtAim(world, player);
        if (started == null || !started.equals(current)) {
            player.sendMessage(Text.translatable("message.basedefense.chemistry.no_gas"), true);
            return stack;
        }
        ChemistrySamples.SampleItem sample = started.sample();
        ItemStack cylinder = ChemistrySamples.findContainer(player, ChemistrySamples.CYLINDER);
        if (cylinder.isEmpty()) {
            ChemistrySamples.notifyMissing(player, ChemistrySamples.CYLINDER);
            return stack;
        }
        Hand hand = player.getActiveHand();
        if (!player.isCreative()) {
            cylinder.decrement(1);
            stack.damage(1, player, p -> p.sendToolBreakStatus(hand));
        }
        player.getInventory().offerOrDrop(new ItemStack(sample));
        player.getItemCooldownManager().set(this, 10);
        var hit = raycast(world, player, RaycastContext.FluidHandling.ANY);
        Vec3d point = hit.getType() == HitResult.Type.BLOCK ? hit.getPos() : player.getEyePos().add(player.getRotationVec(1f).multiply(.6));
        ChemistrySamples.award(player, sample, point);
        return stack;
    }
}
