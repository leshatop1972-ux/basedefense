package com.lesha_top1972.basedefense.skill;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Сохраняемые данные навыков: Сила духа и уровни и пять ячеек навыков каждого игрока. */
public final class SpiritState extends PersistentState {

    public static final String SAVE_ID = "basedefense_spirit";
    public static final int ACTIVE = 3, SLOTS = ACTIVE + 2, MAX_LEVEL = 4;
    private final Map<UUID, java.util.EnumMap<Skill, Integer>> levels = new HashMap<>();
    // Server ticks only. Do not persist across server restarts.
    final Map<UUID, Integer> combatUntil = new HashMap<>();

    public int level(UUID id, Skill skill) {
        var learned = levels.get(id);
        return learned == null ? 0 : learned.getOrDefault(skill, 0);
    }

    int learn(UUID id, Skill skill) {
        int next = Math.min(MAX_LEVEL, level(id, skill) + 1);
        levels.computeIfAbsent(id, k -> new java.util.EnumMap<>(Skill.class)).put(skill, next);
        markDirty();
        return next;
    }

    // The effect amplifier is byte-sized on the wire. Keep the real count separately.
    final Map<UUID, Integer> memories = new HashMap<>();
    public final Map<UUID, Integer> value = new HashMap<>();
    public final Map<UUID, String[]> loadout = new HashMap<>();

    public static SpiritState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(SpiritState::fromNbt, SpiritState::new, SAVE_ID);
    }

    public String[] slots(UUID id) {
        return loadout.computeIfAbsent(id, k -> {
            String[] s = new String[SLOTS];
            java.util.Arrays.fill(s, "");
            return s;
        });
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        NbtList list = new NbtList();
        java.util.Set<UUID> ids = new java.util.HashSet<>(value.keySet());
        ids.addAll(loadout.keySet());
        ids.addAll(levels.keySet());
        ids.addAll(memories.keySet());
        for (UUID id : ids) {
            NbtCompound c = new NbtCompound();
            c.putUuid("id", id);
            if (memories.containsKey(id)) c.putInt("memories",memories.get(id));
            c.putInt("v", value.getOrDefault(id, 0));
            String[] s = slots(id);
            for (int i = 0; i < SLOTS; i++) {
                c.putString("s" + i, s[i]);
            }
            NbtCompound ranks = new NbtCompound();
            for (Skill skill : Skill.values()) ranks.putInt(skill.id, level(id, skill));
            c.put("learned", ranks);
            list.add(c);
        }
        nbt.putBoolean("skillBooks", true);
        nbt.put("players", list);
        return nbt;
    }

    public static SpiritState fromNbt(NbtCompound nbt) {
        SpiritState st = new SpiritState();
        NbtList list = nbt.getList("players", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound c = list.getCompound(i);
            UUID id = c.getUuid("id");
            if (c.getInt("memories")>0) st.memories.put(id,c.getInt("memories"));
            st.value.put(id, c.getInt("v"));
            String[] slots = st.slots(id);
            if (!nbt.getBoolean("skillBooks")) {
                st.markDirty(); // old automatic loadout, keep spirit
                continue;
            }
            var ranks = new java.util.EnumMap<Skill, Integer>(Skill.class);
            NbtCompound saved = c.getCompound("learned");
            for (Skill skill : Skill.values()) {
                int rank = Math.min(MAX_LEVEL, saved.getInt(skill.id));
                if (rank > 0) ranks.put(skill, rank);
            }
            st.levels.put(id, ranks);
            var seen = java.util.EnumSet.noneOf(Skill.class);
            for (int k = 0; k < SLOTS; k++) {
                Skill skill = Skill.byId(c.getString("s" + k));
                if (skill != null && skill.passive() == (k >= ACTIVE)
                        && ranks.containsKey(skill) && seen.add(skill)) slots[k] = skill.id;
            }
        }
        return st;
    }
}
