package com.lesha_top1972.basedefense.weapon;

import net.minecraft.client.item.TooltipContext;
import net.minecraft.item.*;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Rarity;
import net.minecraft.world.World;
import java.util.List;

/** A matched pair in one slot. The second blade is never a second inventory stack. */
public final class BloodBladesItem extends Item {
    public BloodBladesItem(){
        super(new Item.Settings().rarity(Rarity.RARE).maxCount(1));
    }
    @Override public void appendTooltip(ItemStack stack, World world, List<Text> lines, TooltipContext context){
        lines.add(Text.translatable("item.basedefense.blood_blades.combo").formatted(Formatting.GRAY));
        lines.add(Text.translatable("item.basedefense.blood_blades.damage",(int)BloodBladesSequence.DAMAGE).formatted(Formatting.RED));
    }
}
