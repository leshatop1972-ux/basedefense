package com.lesha_top1972.basedefense.effect;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;

/** Значение убывает раз в 10 секунд. Уровень определяет урон при атаке носителя. */
public class BleedEffect extends StatusEffect {

    public BleedEffect() {
        super(StatusEffectCategory.HARMFUL, 0x8A0A14);
    }
}
