package org.oldmods.buildcraft.builders;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.oldmods.buildcraft.transport.PipeBlock;

public final class FrameBlock extends Block {
    public FrameBlock(Properties properties) {
        super(properties);
        BlockState initial = stateDefinition.any();
        for (var property : PipeBlock.CONNECTIONS.values()) initial = initial.setValue(property, false);
        registerDefaultState(initial);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { PipeBlock.CONNECTIONS.values().forEach(builder::add); }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (old.is(this)) return;
        BlockState connected = state;
        for (Direction side : Direction.values()) connected = connected.setValue(PipeBlock.CONNECTIONS.get(side), level.getBlockState(pos.relative(side)).is(this));
        if (connected != state) level.setBlock(pos, connected, Block.UPDATE_CLIENTS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction side : Direction.values()) state = state.setValue(PipeBlock.CONNECTIONS.get(side),
                context.getLevel().getBlockState(context.getClickedPos().relative(side)).is(this));
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction side, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return state.setValue(PipeBlock.CONNECTIONS.get(side), neighbor.is(this));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = Block.box(4, 4, 4, 12, 12, 12);
        for (Direction side : Direction.values()) {
            if (state.getValue(PipeBlock.CONNECTIONS.get(side))) shape = Shapes.or(shape, Block.box(
                    side == Direction.WEST ? 0 : 4, side == Direction.DOWN ? 0 : 4, side == Direction.NORTH ? 0 : 4,
                    side == Direction.EAST ? 16 : 12, side == Direction.UP ? 16 : 12, side == Direction.SOUTH ? 16 : 12));
        }
        return shape;
    }
}
