package com.lesha_top1972.basedefense.chemistry;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;

/** Collect one finite solid formation into an empty specimen jar. */
final class SamplingSpatulaItem extends Item {
    SamplingSpatulaItem(Settings settings) { super(settings); }
    @Override public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
        tooltip.add(Text.translatable("tooltip.basedefense.chemistry.spatula").formatted(Formatting.GRAY));
    }
    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        World world = context.getWorld();
        String id = Chemistry.sourceId(world.getBlockState(context.getBlockPos()).getBlock());
        ChemistrySamples.SampleItem sample = id == null ? null : ChemistrySamples.get(id);
        if (sample == null || sample.phase() != ChemistrySamples.Phase.SOLID) return ActionResult.PASS;
        if (world.isClient) return ActionResult.SUCCESS;
        if (!(context.getPlayer() instanceof ServerPlayerEntity player) || player.isSpectator()
                || !ChemistrySamples.canModify(player, context.getBlockPos()) || player.getItemCooldownManager().isCoolingDown(this)) return ActionResult.FAIL;
        ItemStack jar = ChemistrySamples.findContainer(player, ChemistrySamples.JAR);
        if (jar.isEmpty()) {
            ChemistrySamples.notifyMissing(player, ChemistrySamples.JAR);
            return ActionResult.FAIL;
        }
        if (!world.setBlockState(context.getBlockPos(), Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL)) return ActionResult.FAIL;
        if (!player.isCreative()) {
            jar.decrement(1);
            context.getStack().damage(1, player, p -> p.sendToolBreakStatus(context.getHand()));
        }
        player.getInventory().offerOrDrop(new ItemStack(sample));
        player.getItemCooldownManager().set(this, 8);
        ChemistrySamples.award(player, sample, Vec3d.ofCenter(context.getBlockPos()));
        return ActionResult.CONSUME;
    }
}
