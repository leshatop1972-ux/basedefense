package com.lesha_top1972.basedefense.chemistry;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.WorldView;

import java.util.function.Supplier;

/** A finite natural pool. Sampling will be introduced with the laboratory equipment. */
final class StillChemistryFluid extends Fluid {
    private final Supplier<Block> block;
    private final int depth;
    private final VoxelShape[] shapes = new VoxelShape[4];

    StillChemistryFluid(Supplier<Block> block, int depth) {
        this.block = block;
        this.depth = depth;
        for (int i = 0; i < shapes.length; i++) {
            shapes[i] = Block.createCuboidShape(0, 0, 0, 16, depth * (i + 1) / 4.0, 16);
        }
    }

    @Override public Item getBucketItem() { return Items.AIR; }
    @Override protected boolean canBeReplacedWith(FluidState state, BlockView world, BlockPos pos, Fluid fluid, Direction direction) { return false; }
    @Override protected Vec3d getVelocity(BlockView world, BlockPos pos, FluidState state) { return Vec3d.ZERO; }
    @Override public int getTickRate(WorldView world) { return 20; }
    @Override protected float getBlastResistance() { return 0.1f; }
    @Override public float getHeight(FluidState state, BlockView world, BlockPos pos) {
        return getHeight(state) * portions(world, pos) / 4f;
    }
    private int portions(BlockView world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.contains(ReservoirBlock.PORTIONS) ? state.get(ReservoirBlock.PORTIONS) : 4;
    }
    @Override public float getHeight(FluidState state) { return depth / 16f; }
    @Override protected BlockState toBlockState(FluidState state) { return block.get().getDefaultState(); }
    @Override public boolean isStill(FluidState state) { return true; }
    @Override public int getLevel(FluidState state) { return Math.max(1, depth / 2); }
    @Override public VoxelShape getShape(FluidState state, BlockView world, BlockPos pos) { return shapes[portions(world, pos) - 1]; }
}
