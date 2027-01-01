package com.lesha_top1972.basedefense.item;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.PersistentState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The vanilla overlay is backed by a saved deadline per player and syringe type. */
final class SyringeCooldowns extends PersistentState {
    private static final String SAVE_ID = "basedefense_syringe_cooldowns";
    private final Map<UUID, long[]> deadlines = new HashMap<>();

    static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> sync(newPlayer));
    }

    private static SyringeCooldowns state(ServerPlayerEntity player) {
        return player.getServer().getOverworld().getPersistentStateManager()
                .getOrCreate(SyringeCooldowns::read, SyringeCooldowns::new, SAVE_ID);
    }

    private static long now(ServerPlayerEntity player) {
        return player.getServer().getOverworld().getTime();
    }

    static int remaining(ServerPlayerEntity player, SyringeItem.Formula formula) {
        long[] entry = state(player).deadlines.get(player.getUuid());
        return entry == null ? 0 : (int)Math.max(0L, Math.min(SyringeItem.COOLDOWN_TICKS, entry[formula.ordinal()] - now(player)));
    }

    static void start(ServerPlayerEntity player, SyringeItem syringe) {
        SyringeCooldowns s = state(player);
        long now = now(player);
        // Prune expired records when a new cooldown is committed.
        s.deadlines.entrySet().removeIf(e -> java.util.Arrays.stream(e.getValue()).allMatch(expiry -> expiry <= now));
        s.deadlines.computeIfAbsent(player.getUuid(), id -> new long[SyringeItem.Formula.values().length])
                [syringe.formula().ordinal()] = now + SyringeItem.COOLDOWN_TICKS;
        s.markDirty();
        player.getItemCooldownManager().set(syringe, SyringeItem.COOLDOWN_TICKS);
    }

    static void sync(ServerPlayerEntity player) {
        for (SyringeItem syringe : new SyringeItem[]{(SyringeItem)ModItems.ADRENALINE_SYRINGE,
                (SyringeItem)ModItems.NEUROSTIM_SYRINGE, (SyringeItem)ModItems.OVERDRIVE_SYRINGE}) {
            int left = remaining(player, syringe.formula());
            if (left > 0) player.getItemCooldownManager().set(syringe, left);
        }
    }

    static SyringeCooldowns read(NbtCompound nbt) {
        SyringeCooldowns state = new SyringeCooldowns();
        NbtList list = nbt.getList("players", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound entry = list.getCompound(i);
            if (!entry.containsUuid("id")) continue;
            long[] times = new long[SyringeItem.Formula.values().length];
            for (SyringeItem.Formula formula : SyringeItem.Formula.values()) times[formula.ordinal()] = entry.getLong(formula.name());
            state.deadlines.put(entry.getUuid("id"), times);
        }
        return state;
    }

    @Override public NbtCompound writeNbt(NbtCompound nbt) {
        NbtList list = new NbtList();
        deadlines.forEach((id, times) -> {
            NbtCompound entry = new NbtCompound();
            entry.putUuid("id", id);
            for (SyringeItem.Formula formula : SyringeItem.Formula.values()) entry.putLong(formula.name(), times[formula.ordinal()]);
            list.add(entry);
        });
        nbt.put("players", list);
        return nbt;
    }
}
