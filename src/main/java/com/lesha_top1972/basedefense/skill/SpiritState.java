package com.lesha_top1972.basedefense.skill;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Сохраняемые данные навыков: Сила духа и четыре ячейки навыков каждого игрока. */
public final class SpiritState extends PersistentState {

    public static final String SAVE_ID = "basedefense_spirit";
    public static final int SLOTS = 4;

    public final Map<UUID, Integer> value = new HashMap<>();
    public final Map<UUID, String[]> loadout = new HashMap<>();

    public static SpiritState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(SpiritState::fromNbt, SpiritState::new, SAVE_ID);
    }

    public String[] slots(UUID id) {
        return loadout.computeIfAbsent(id, k -> {
            String[] s = new String[SLOTS];
            java.util.Arrays.fill(s, "");
            s[0] = Skill.BLOCK.id;
            s[1] = Skill.BLOCK_TREMOR.id;
            s[2] = Skill.STRENGTH_TEST.id;
            return s;
        });
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        NbtList list = new NbtList();
        java.util.Set<UUID> ids = new java.util.HashSet<>(value.keySet());
        ids.addAll(loadout.keySet());
        for (UUID id : ids) {
            NbtCompound c = new NbtCompound();
            c.putUuid("id", id);
            c.putInt("v", value.getOrDefault(id, 0));
            String[] s = slots(id);
            for (int i = 0; i < SLOTS; i++) {
                c.putString("s" + i, s[i]);
            }
            list.add(c);
        }
        nbt.putBoolean("strengthTestSlots", true);
        nbt.put("players", list);
        return nbt;
    }

    public static SpiritState fromNbt(NbtCompound nbt) {
        SpiritState st = new SpiritState();
        NbtList list = nbt.getList("players", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound c = list.getCompound(i);
            UUID id = c.getUuid("id");
            st.value.put(id, c.getInt("v"));
            String[] s = new String[SLOTS];
            for (int k = 0; k < SLOTS; k++) {
                s[k] = c.getString("s" + k);
            }
            if (!nbt.getBoolean("strengthTestSlots") && s[2].isEmpty()
                    && !java.util.Arrays.asList(s).contains(Skill.STRENGTH_TEST.id)) {
                s[2] = Skill.STRENGTH_TEST.id;
                st.markDirty();
            }
            st.loadout.put(id, s);
        }
        return st;
    }
}
