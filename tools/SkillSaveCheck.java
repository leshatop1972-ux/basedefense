package com.lesha_top1972.basedefense.skill;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.UUID;

public final class SkillSaveCheck {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static SpiritState reload(SpiritState state) throws Exception {
        var bytes = new ByteArrayOutputStream();
        NbtIo.writeCompressed(state.writeNbt(new NbtCompound()), bytes);
        return SpiritState.fromNbt(NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray())));
    }

    public static void main(String[] args) throws Exception {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        SpiritState state = new SpiritState();
        state.learn(a, Skill.BLOCK);
        state.learn(a, Skill.BLOCK);
        state.assign(a, false, 0, Skill.BLOCK.id);
        state = reload(state);
        check(state.slots(a, true)[0].equals(Skill.BLOCK.id), "initial copy");
        state.assign(a, true, 0, Skill.METAL_RING.id);
        state.assign(a, true, 2, Skill.METAL_RING.id);
        state.assign(b, true, 1, Skill.STORM_WING.id);
        check(state.isDirty(), "changes must schedule a save");
        state = reload(reload(state));
        check(state.level(a, Skill.BLOCK) == 2 && state.level(b, Skill.BLOCK) == 0, "ranks");
        check(state.slots(a, false)[0].equals(Skill.BLOCK.id), "survival loadout");
        check(state.slots(a, true)[0].isEmpty() && state.slots(a, true)[2].equals(Skill.METAL_RING.id), "move");
        check(state.slots(b, true)[1].equals(Skill.STORM_WING.id) && state.slots(b, false)[1].isEmpty(), "creative only");
        for (Skill skill : Skill.values()) {
            check(state.available(b, skill, true) && !state.available(b, skill, false), "mode " + skill);
        }
        var data = state.writeNbt(new NbtCompound());
        data.remove("skillBooks");
        for (var player : data.getList("players", NbtElement.COMPOUND_TYPE)) {
            var tag = (NbtCompound) player;
            tag.putString("s2", Skill.METAL_RING.id);
            tag.getCompound("creative").putString("s3", Skill.BLOCK.id);
        }
        state = SpiritState.fromNbt(data);
        check(state.level(a, Skill.BLOCK) == 2 && state.slots(a)[0].equals(Skill.BLOCK.id), "missing flag");
        check(state.slots(a)[2].isEmpty() && state.slots(a, true)[3].isEmpty(), "invalid slots");
        System.out.println("Skill ranks and separate creative/survival slots survived compressed NBT reloads");
    }
}
