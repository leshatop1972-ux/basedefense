package com.lesha_top1972.basedefense.chemistry;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsage;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.List;

/** 250 ml per bottle. Ordinary Minecraft water is renewable; special pools are finite. */
final class SampleBottleItem extends Item {
    SampleBottleItem(Settings settings) { super(settings); }
    @Override public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
        tooltip.add(Text.translatable("tooltip.basedefense.chemistry.bottle").formatted(Formatting.GRAY));
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        return collect(context.getWorld(), context.getPlayer(), context.getHand(), context.getBlockPos());
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        var hit = raycast(world, user, RaycastContext.FluidHandling.ANY);
        if (hit.getType() != HitResult.Type.BLOCK) return TypedActionResult.pass(user.getStackInHand(hand));
        ActionResult result = collect(world, user, hand, hit.getBlockPos());
        return new TypedActionResult<>(result, user.getStackInHand(hand));
    }

    private ActionResult collect(World world, PlayerEntity user, Hand hand, BlockPos pos) {
        if (user == null) return ActionResult.PASS;
        String id = Chemistry.sourceId(world, pos);
        ChemistrySamples.SampleItem sample = id == null ? null : ChemistrySamples.get(id);
        if (sample == null || sample.phase() != ChemistrySamples.Phase.LIQUID) return ActionResult.PASS;
        if (world.isClient) return ActionResult.SUCCESS;
        if (!(user instanceof ServerPlayerEntity player) || player.isSpectator()
                || player.getItemCooldownManager().isCoolingDown(this) || !player.getStackInHand(hand).isOf(this)) return ActionResult.FAIL;
        BlockState old = world.getBlockState(pos);
        if (old.isOf(Chemistry.HEMATIC_FLUID) || old.getBlock() instanceof ReservoirBlock) {
            if (!ChemistrySamples.canModify(player, pos)) return ActionResult.FAIL;
            BlockState next = old.contains(ReservoirBlock.PORTIONS) && old.get(ReservoirBlock.PORTIONS) > 1
                    ? old.with(ReservoirBlock.PORTIONS, old.get(ReservoirBlock.PORTIONS) - 1)
                    : Blocks.AIR.getDefaultState();
            // Explicit AIR on the last portion: removeBlock would preserve the block's own fluid state.
            if (!world.setBlockState(pos, next, Block.NOTIFY_ALL)) return ActionResult.FAIL;
        }
        ItemStack filled = new ItemStack(sample);
        player.setStackInHand(hand, ItemUsage.exchangeStack(player.getStackInHand(hand), player, filled, false));
        player.getItemCooldownManager().set(this, 10);
        ChemistrySamples.award(player, sample, Vec3d.ofCenter(pos));
        return ActionResult.CONSUME;
    }
}
