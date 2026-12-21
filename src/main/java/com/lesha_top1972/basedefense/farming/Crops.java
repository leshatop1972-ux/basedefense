package com.lesha_top1972.basedefense.farming;

import net.minecraft.block.BlockState;
import net.minecraft.block.CropBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.LightType;

/**
 * Рост культур (пшеница, морковь, картофель, свёкла — всё, что CropBlock):
 * растут вдвое дольше (проходит половина «случайных тиков» роста), а урожай со спелых — вдвое больше;
 * нужен свет ≥ 9 «настоящий»: днём солнце, ночью — только лампы/факелы рядом (в ванилле ночью тоже росли).
 * В помещении с освещением растут.
 */
public final class Crops {

    public static final int MIN_LIGHT = 9;
    /** Доля тиков роста, которые проходят (вдвое дольше ванилы). */
    public static final float GROW_NORMAL = 0.5f;
    /** Во сколько раз больше урожай со спелой культуры. */
    public static final int HARVEST_MULTIPLIER = 2;

    private Crops() {
    }

    /** @return true — ванильный рост в этот тик пропустить. */
    public static boolean blockGrowth(CropBlock crop, BlockState state, ServerWorld w, BlockPos pos, Random r) {
        if (light(w, pos) < MIN_LIGHT) {
            return true;
        }
        return r.nextFloat() >= GROW_NORMAL;
    }

    /** «Настоящий» свет: от блоков или от неба с учётом времени суток (ночью небо тёмное). */
    public static int light(ServerWorld w, BlockPos pos) {
        int block = w.getLightLevel(LightType.BLOCK, pos);
        int sky = w.getLightLevel(LightType.SKY, pos) - w.getAmbientDarkness();
        return Math.max(block, sky);
    }
}
