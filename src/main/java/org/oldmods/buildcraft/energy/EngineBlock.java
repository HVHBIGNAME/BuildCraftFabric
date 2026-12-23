package org.oldmods.buildcraft.energy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

import org.oldmods.buildcraft.fabric.BuildCraftBlockEntities;

public final class EngineBlock extends BaseEntityBlock {
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 4);
    public static final IntegerProperty STROKE = IntegerProperty.create("stroke", 0, 4);
    private final boolean redstone;

    public EngineBlock(boolean redstone, Properties properties) {
        super(properties);
        this.redstone = redstone;
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.FACING, Direction.UP)
                .setValue(STAGE, 0).setValue(STROKE, 0));
    }

    public boolean isRedstoneEngine() { return redstone; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.FACING, STAGE, STROKE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getNearestLookingDirection().getOpposite();
        for (Direction side : Direction.values()) {
            BlockPos target = context.getClickedPos().relative(side);
            if (context.getLevel().hasChunkAt(target) && context.getLevel().getBlockEntity(target) instanceof MjReceiver) {
                facing = side;
                break;
            }
        }
        return defaultBlockState().setValue(BlockStateProperties.FACING, facing);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof EngineBlockEntity engine) player.openMenu(engine);
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new EngineBlockEntity(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, BuildCraftBlockEntities.ENGINE, EngineBlockEntity::tick);
    }
}
