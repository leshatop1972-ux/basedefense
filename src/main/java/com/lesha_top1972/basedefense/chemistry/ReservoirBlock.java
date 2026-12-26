package com.lesha_top1972.basedefense.chemistry;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;

/** Four 250 ml portions of stationary liquid; old block states default to a full reservoir. */
final class ReservoirBlock extends Block {
    static final IntProperty PORTIONS = IntProperty.of("portions", 1, 4);
    private static final VoxelShape[] SHAPES = new VoxelShape[4];
    static {
        for (int i = 0; i < 4; i++) SHAPES[i] = createCuboidShape(0, 0, 0, 16, 14 * (i + 1) / 4.0, 16);
    }
    private final Fluid fluid;
    ReservoirBlock(Settings settings, Fluid fluid) {
        super(settings.dynamicBounds());
        this.fluid = fluid;
        setDefaultState(getDefaultState().with(PORTIONS, 4));
    }

    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(PORTIONS); }
    @Override public FluidState getFluidState(BlockState state) { return fluid == null ? super.getFluidState(state) : fluid.getDefaultState(); }
    @Override public BlockRenderType getRenderType(BlockState state) { return BlockRenderType.INVISIBLE; }
    @Override public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPES[state.get(PORTIONS) - 1];
    }
    @Override public boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        return world.getBlockState(pos.down()).isSideSolidFullSquare(world, pos.down(), Direction.UP);
    }
    @Override public BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighborState,
                                                          WorldAccess world, BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.DOWN && !state.canPlaceAt(world, pos)) return Blocks.AIR.getDefaultState();
        return super.getStateForNeighborUpdate(state, direction, neighborState, world, pos, neighborPos);
    }
}
