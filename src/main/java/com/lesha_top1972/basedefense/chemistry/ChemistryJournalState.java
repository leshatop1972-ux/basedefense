package com.lesha_top1972.basedefense.chemistry;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.world.PersistentState;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** World-wide, server-owned knowledge. Kept in the overworld so all dimensions share the journal. */
public final class ChemistryJournalState extends PersistentState {
    private static final String SAVE_ID = "basedefense_chemistry";
    public static final Identifier SYNC = Chemistry.id("chemistry_journal_v3");
    public record Discovery(String source, String researcher, long day, boolean sampled) {}
    private final Map<String, Discovery> discoveries = new LinkedHashMap<>();
    private final Set<String> analyses = new LinkedHashSet<>();
    private final Set<String> experiments = new LinkedHashSet<>();
    public boolean analyzed(String source) { return analyses.contains(source); }
    public boolean recordAnalysis(String source) {
        if (LabData.source(source) == null || !analyses.add(source)) return false;
        markDirty(); return true;
    }
    public boolean recordExperiment(String id) {
        if (LabData.experiment(id) == null || !experiments.add(id)) return false;
        markDirty(); return true;
    }
    public Set<String> analyses() { return Set.copyOf(analyses); }
    public Set<String> experiments() { return Set.copyOf(experiments); }
    private static NbtList strings(Set<String> values) {
        NbtList list = new NbtList(); for (String value : values) list.add(NbtString.of(value)); return list;
    }
    private static void readStrings(NbtCompound nbt, String key, java.util.function.Consumer<String> accept) {
        NbtList list = nbt.getList(key, NbtElement.STRING_TYPE);
        for (int i=0;i<list.size();i++) accept.accept(list.getString(i));
    }

    public static ChemistryJournalState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager()
                .getOrCreate(ChemistryJournalState::fromNbt, ChemistryJournalState::new, SAVE_ID);
    }

    public boolean contains(String source) { return discoveries.containsKey(source); }

    public boolean discover(String source, ServerPlayerEntity player) {
        if (contains(source) || !Chemistry.knownSource(source)) return false;
        long day = Math.max(1, player.getServer().getOverworld().getTimeOfDay() / 24000L + 1);
        discoveries.put(source, new Discovery(source, player.getGameProfile().getName(), day, false));
        markDirty();
        return true;
    }

    public boolean isSampled(String source) {
        Discovery entry = discoveries.get(source);
        return entry != null && entry.sampled();
    }

    /** Preserve the first observation, while recording that an actual sample was acquired. */
    public boolean acquire(String source, ServerPlayerEntity player) {
        if (!Chemistry.knownSource(source) || isSampled(source)) return false;
        discover(source, player);
        Discovery first = discoveries.get(source);
        discoveries.put(source, new Discovery(source, first.researcher(), first.day(), true));
        markDirty();
        return true;
    }

    public List<Discovery> discoveries() { return List.copyOf(discoveries.values()); }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        NbtList list = new NbtList();
        for (Discovery entry : discoveries.values()) {
            NbtCompound tag = new NbtCompound();
            tag.putString("Source", entry.source());
            tag.putString("Researcher", entry.researcher());
            tag.putLong("Day", entry.day());
            tag.putBoolean("Sampled", entry.sampled());
            list.add(tag);
        }
        nbt.put("Discoveries", list);
        nbt.put("Analyses", strings(analyses));
        nbt.put("Experiments", strings(experiments));
        return nbt;
    }

    private static ChemistryJournalState fromNbt(NbtCompound nbt) {
        ChemistryJournalState state = new ChemistryJournalState();
        NbtList list = nbt.getList("Discoveries", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound tag = list.getCompound(i);
            String source = tag.getString("Source");
            if (Chemistry.knownSource(source)) {
                state.discoveries.putIfAbsent(source, new Discovery(source, tag.getString("Researcher"), tag.getLong("Day"), tag.getBoolean("Sampled")));
            }
        }
        readStrings(nbt, "Analyses", id -> { if (LabData.source(id) != null) state.analyses.add(id); });
        readStrings(nbt, "Experiments", id -> { if (LabData.experiment(id) != null) state.experiments.add(id); });
        return state;
    }

    public static void send(ServerPlayerEntity player, ChemistryJournalState state, boolean open) {
        if (!ServerPlayNetworking.canSend(player, SYNC)) return;
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeBoolean(open);
        buf.writeVarInt(state.discoveries.size());
        for (Discovery entry : state.discoveries.values()) {
            buf.writeString(entry.source());
            buf.writeString(entry.researcher());
            buf.writeLong(entry.day());
            buf.writeBoolean(entry.sampled());
        }
        buf.writeVarInt(state.analyses.size());
        for (String source : state.analyses) buf.writeString(source);
        buf.writeVarInt(state.experiments.size());
        for (String id : state.experiments) buf.writeString(id);
        ServerPlayNetworking.send(player, SYNC, buf);
    }

    public static void broadcast(MinecraftServer server, ChemistryJournalState state) {
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) send(player, state, false);
    }
}
