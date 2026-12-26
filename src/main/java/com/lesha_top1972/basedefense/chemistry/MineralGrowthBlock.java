package com.lesha_top1972.basedefense.chemistry;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;

/** A cluster on a vertical rock face. FACING points out of its supporting wall. */
final class MineralGrowthBlock extends Block {
    static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;

    MineralGrowthBlock(Settings settings) {
        super(settings);
        setDefaultState(getDefaultState().with(FACING, Direction.NORTH));
    }

    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(FACING); }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        Direction face = context.getSide();
        if (!face.getAxis().isHorizontal()) face = context.getHorizontalPlayerFacing().getOpposite();
        BlockState state = getDefaultState().with(FACING, face);
        return state.canPlaceAt(context.getWorld(), context.getBlockPos()) ? state : null;
    }

    @Override
    public boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        Direction face = state.get(FACING);
        BlockPos support = pos.offset(face.getOpposite());
        return world.getBlockState(support).isSideSolidFullSquare(world, support, face);
    }

    @Override
    public BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighbor, WorldAccess world,
                                               BlockPos pos, BlockPos neighborPos) {
        if (direction == state.get(FACING).getOpposite() && !state.canPlaceAt(world, pos)) return Blocks.AIR.getDefaultState();
        return super.getStateForNeighborUpdate(state, direction, neighbor, world, pos, neighborPos);
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return switch (state.get(FACING)) {
            case NORTH -> createCuboidShape(1, 2, 9, 15, 14, 16);
            case SOUTH -> createCuboidShape(1, 2, 0, 15, 14, 7);
            case EAST -> createCuboidShape(0, 2, 1, 7, 14, 15);
            case WEST -> createCuboidShape(9, 2, 1, 16, 14, 15);
            default -> createCuboidShape(1, 2, 9, 15, 14, 16);
        };
    }
}
