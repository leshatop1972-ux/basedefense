package com.lesha_top1972.basedefense.chemistry;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.joml.Vector3f;

/** Geological gas source with local ambient effects. No damage, ignition or gas storage yet. */
final class GasVentBlock extends Block {
    enum Kind { GEOTHERMAL, CARBON_DIOXIDE, NATURAL_GAS }
    private final Kind kind;
    private final SoundEvent sound;

    GasVentBlock(Settings settings, Kind kind, SoundEvent sound) {
        super(settings);
        this.kind = kind;
        this.sound = sound;
    }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        if (!world.isAir(pos.up())) return;
        double x = pos.getX() + .5, y = pos.getY() + 1.03, z = pos.getZ() + .5;
        double dx = (random.nextDouble() - .5) * .26, dz = (random.nextDouble() - .5) * .26;
        switch (kind) {
            case GEOTHERMAL -> {
                world.addParticle(ParticleTypes.CLOUD, x + dx, y, z + dz, dx * .06, .055, dz * .06);
                world.addParticle(new DustParticleEffect(new Vector3f(.78f, .72f, .35f), .85f),
                        x + dx, y + .1, z + dz, 0, 0, 0);
            }
            case CARBON_DIOXIDE -> world.addParticle(ParticleTypes.CLOUD, x + dx, y, z + dz, dx * .3, .012, dz * .3);
            case NATURAL_GAS -> {
                world.addParticle(ParticleTypes.SMOKE, x + dx, y, z + dz, dx * .06, .045, dz * .06);
                if (random.nextBoolean()) world.addParticle(ParticleTypes.CLOUD, x + dx, y + .05, z + dz, 0, .02, 0);
            }
        }
        if (random.nextInt(18) == 0) {
            world.playSound(x, y, z, sound, SoundCategory.BLOCKS, .36f, .9f + random.nextFloat() * .2f, false);
        }
    }
}
