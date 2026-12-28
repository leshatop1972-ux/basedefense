package com.lesha_top1972.basedefense.weapon;

import net.minecraft.client.item.TooltipContext;
import net.minecraft.item.*;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Rarity;
import net.minecraft.world.World;
import java.util.List;

/** The server supplies the individual strike values, so no vanilla swing modifier is needed. */
public final class HammerItem extends Item {
    public HammerItem(){
        super(new Item.Settings().maxDamage(1500).rarity(Rarity.RARE));
    }
    @Override public void appendTooltip(ItemStack stack,World world,List<Text> lines,TooltipContext context){
        lines.add(Text.translatable("item.basedefense.hammer.combo").formatted(Formatting.GRAY));
        lines.add(Text.translatable("item.basedefense.hammer.damage",
                HammerSequence.Beat.DRIVE.damage,HammerSequence.Beat.HOOK.damage,
                HammerSequence.Beat.WHEEL.damage,HammerSequence.Beat.ANVIL.damage).formatted(Formatting.GOLD));
    }
}
