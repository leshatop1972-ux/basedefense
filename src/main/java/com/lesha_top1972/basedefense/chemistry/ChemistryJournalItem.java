package com.lesha_top1972.basedefense.chemistry;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** A normal craftable book. Right click a source to record observation, or open in air. */
final class ChemistryJournalItem extends Item {
    ChemistryJournalItem(Settings settings) { super(settings); }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (user instanceof ServerPlayerEntity player && player.getServer() != null) {
            ChemistryJournalState state = ChemistryJournalState.get(player.getServer());
            // Water is usually targeted by item-use, not useOnBlock. Include fluid surfaces in the raycast.
            var hit = raycast(world, user, RaycastContext.FluidHandling.ANY);
            String source = hit.getType() == HitResult.Type.BLOCK ? Chemistry.sourceId(world, hit.getBlockPos()) : null;
            if (source == null && hit.getType() == HitResult.Type.MISS && world.getRegistryKey().equals(World.OVERWORLD)) {
                source = "atmospheric_air";
            }
            if (source != null && state.discover(source, player)) ChemistryJournalState.broadcast(player.getServer(), state);
            ChemistryJournalState.send(player, state, true);
        }
        return TypedActionResult.success(user.getStackInHand(hand), world.isClient);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        String source = Chemistry.sourceId(context.getWorld(), context.getBlockPos());
        if (source == null) return ActionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayerEntity player && player.getServer() != null) {
            ChemistryJournalState state = ChemistryJournalState.get(player.getServer());
            if (state.discover(source, player)) {
                ChemistryJournalState.broadcast(player.getServer(), state);
            }
            ChemistryJournalState.send(player, state, true);
        }
        return ActionResult.success(context.getWorld().isClient);
    }
}
