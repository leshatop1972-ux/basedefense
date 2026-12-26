package com.lesha_top1972.basedefense.chemistry;

import net.minecraft.block.*;
import net.minecraft.block.entity.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.*;
import net.minecraft.util.*;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import net.minecraft.util.shape.*;
import net.minecraft.world.*;
import org.jetbrains.annotations.Nullable;

public final class LabBlock extends BlockWithEntity {
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVE = Properties.LIT;
    private final LabEquipment.Kind kind;
    private final VoxelShape shape;
    public LabBlock(LabEquipment.Kind kind, Settings settings) {
        super(settings);
        this.kind = kind;
        shape = switch (kind) {
            case MORTAR -> VoxelShapes.union(createCuboidShape(1,0,1,15,3,15), createCuboidShape(3,3,3,13,10,13), createCuboidShape(6,10,5,11,15,11));
            case FILTER -> VoxelShapes.union(createCuboidShape(1,0,1,15,2,15), createCuboidShape(2,2,2,14,15,14));
            case REACTION -> createCuboidShape(0,0,0,16,15,16);
            default -> createCuboidShape(1,0,1,15,15,15);
        };
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH).with(ACTIVE, false));
    }
    public LabEquipment.Kind kind() { return kind; }
    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(FACING, ACTIVE); }
    @Override public BlockState getPlacementState(ItemPlacementContext ctx) { return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite()); }
    @Override public BlockState rotate(BlockState state, BlockRotation rotation) { return state.with(FACING, rotation.rotate(state.get(FACING))); }
    @Override public BlockState mirror(BlockState state, BlockMirror mirror) { return rotate(state, mirror.getRotation(state.get(FACING))); }
    @Override public BlockRenderType getRenderType(BlockState state) { return BlockRenderType.MODEL; }
    @Override public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext ctx) { return shape; }
    @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new LabBlockEntity(pos, state); }
    @Nullable @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return world.isClient ? null : checkType(type, LabEquipment.ENTITY, LabBlockEntity::tick);
    }
    @Override public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (!world.isClient && world.getBlockEntity(pos) instanceof LabBlockEntity lab) player.openHandledScreen(lab);
        return ActionResult.success(world.isClient);
    }
    @Override public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState next, boolean moved) {
        if (!state.isOf(next.getBlock())) {
            if (!world.isClient && world.getBlockEntity(pos) instanceof LabBlockEntity lab) lab.dropAll(world, pos);
            super.onStateReplaced(state, world, pos, next, moved);
        }
    }
}
