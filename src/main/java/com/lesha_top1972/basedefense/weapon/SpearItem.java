package com.lesha_top1972.basedefense.weapon;

import net.minecraft.client.item.TooltipContext;
import net.minecraft.item.*;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;
import java.util.List;

public final class SpearItem extends SwordItem {
    public SpearItem() { super(ToolMaterials.IRON,2,-2f,new Item.Settings().maxDamage(1200)); }

    @Override public void appendTooltip(ItemStack stack,World world,List<Text> lines,TooltipContext context) {
        lines.add(Text.translatable("item.basedefense.spear.combo").formatted(Formatting.GRAY));
        lines.add(Text.translatable("item.basedefense.spear.tip").formatted(Formatting.AQUA));
    }
}
