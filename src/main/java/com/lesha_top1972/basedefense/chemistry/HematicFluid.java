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

/** A shallow viscous fluid. No flow or bucket filling until the chemistry equipment is introduced. */
final class HematicFluid extends Fluid {
    private static final VoxelShape SHAPE = Block.createCuboidShape(0, 0, 0, 16, 2, 16);
    @Override public Item getBucketItem() { return Items.AIR; }
    @Override protected boolean canBeReplacedWith(FluidState state, BlockView world, BlockPos pos, Fluid fluid, Direction direction) { return false; }
    @Override protected Vec3d getVelocity(BlockView world, BlockPos pos, FluidState state) { return Vec3d.ZERO; }
    @Override public int getTickRate(WorldView world) { return 20; }
    @Override protected float getBlastResistance() { return 0.1f; }
    @Override public float getHeight(FluidState state, BlockView world, BlockPos pos) { return getHeight(state); }
    @Override public float getHeight(FluidState state) { return 0.125f; }
    @Override protected BlockState toBlockState(FluidState state) { return Chemistry.HEMATIC_FLUID.getDefaultState(); }
    @Override public boolean isStill(FluidState state) { return true; }
    @Override public int getLevel(FluidState state) { return 1; }
    @Override public VoxelShape getShape(FluidState state, BlockView world, BlockPos pos) { return SHAPE; }
}
