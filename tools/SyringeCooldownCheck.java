package com.lesha_top1972.basedefense.item;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtElement;
import java.util.UUID;

/** Independent deadlines must survive serialization, including the absence of one type. */
public final class SyringeCooldownCheck {
    public static void main(String[] args) {
        UUID id=UUID.fromString("6b11b51a-9a7f-4efb-8908-a474f4ed54e0");
        NbtCompound entry=new NbtCompound();
        entry.putUuid("id",id);
        entry.putLong("ADRENALINE",1234);
        entry.putLong("NEUROSTIM",1467);
        entry.putLong("OVERDRIVE",1789);
        NbtCompound other=new NbtCompound();
        other.putUuid("id",UUID.fromString("6b11b51a-9a7f-4efb-8908-a474f4ed54e1"));
        other.putLong("OVERDRIVE",2300);
        NbtList list=new NbtList(); list.add(entry);list.add(other);
        NbtCompound input=new NbtCompound(); input.put("players",list);
        NbtCompound encoded=SyringeCooldowns.read(input).writeNbt(new NbtCompound());
        NbtList decoded=encoded.getList("players",NbtElement.COMPOUND_TYPE);
        if(decoded.size()!=2)throw new AssertionError("lost player");
        for(int i=0;i<decoded.size();i++){
            NbtCompound data=decoded.getCompound(i);
            boolean first=data.getUuid("id").equals(id);
            if(data.getLong("ADRENALINE")!=(first?1234:0)
                    ||data.getLong("NEUROSTIM")!=(first?1467:0)
                    ||data.getLong("OVERDRIVE")!=(first?1789:2300))
                throw new AssertionError("deadline changed");
        }
        System.out.println("Per-player independent cooldown NBT roundtrip OK");
    }
}
