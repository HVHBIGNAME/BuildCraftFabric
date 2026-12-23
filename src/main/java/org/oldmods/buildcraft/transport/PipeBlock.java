package org.oldmods.buildcraft.transport;

import java.util.EnumMap;
import java.util.Map;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.oldmods.buildcraft.fabric.BuildCraftBlockEntities;

public class PipeBlock extends BaseEntityBlock {
    public static final Map<Direction, BooleanProperty> CONNECTIONS = new EnumMap<>(Direction.class);
    private static final VoxelShape CENTER = Block.box(4, 4, 4, 12, 12, 12);
    private static final Map<Direction, VoxelShape> ARMS = new EnumMap<>(Direction.class);

    static {
        for (Direction direction : Direction.values()) {
            CONNECTIONS.put(direction, BooleanProperty.create(direction.getSerializedName()));
            ARMS.put(direction, Block.box(
                    direction == Direction.WEST ? 0 : 4, direction == Direction.DOWN ? 0 : 4,
                    direction == Direction.NORTH ? 0 : 4, direction == Direction.EAST ? 16 : 12,
                    direction == Direction.UP ? 16 : 12, direction == Direction.SOUTH ? 16 : 12));
        }
    }

    private final PipeKind kind;

    public PipeBlock(PipeKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        BlockState initial = stateDefinition.any().setValue(BlockStateProperties.FACING, Direction.NORTH);
        for (BooleanProperty property : CONNECTIONS.values()) initial = initial.setValue(property, false);
        registerDefaultState(initial);
    }

    public PipeKind kind() { return kind; }
    public boolean carriesFluids() { return false; }
    public boolean carriesPower() { return false; }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (old.is(this)) return;
        BlockState connected = state;
        for (Direction side : Direction.values()) connected = connected.setValue(CONNECTIONS.get(side),
                connects(level, pos, side, level.getBlockState(pos.relative(side))));
        if (connected != state) level.setBlock(pos, connected, Block.UPDATE_CLIENTS);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.FACING);
        CONNECTIONS.values().forEach(builder::add);
    }

    public boolean connects(LevelReader level, BlockPos pos, Direction side, BlockState neighbor) {
        if (neighbor.getBlock() instanceof PipeBlock pipe) {
            return carriesFluids() == pipe.carriesFluids() && carriesPower() == pipe.carriesPower()
                    && kind.connectsTo(pipe.kind);
        }
        if (carriesPower()) return false;
        if (kind == PipeKind.SANDSTONE) return false;
        if (level instanceof Level world && world.hasChunkAt(pos.relative(side))) {
            var storage = ItemStorage.SIDED.find(world, pos.relative(side), side.getOpposite());
            return storage != null && storage.supportsInsertion();
        }
        return false;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState result = defaultBlockState().setValue(BlockStateProperties.FACING,
                kind == PipeKind.WOOD ? context.getClickedFace().getOpposite() : context.getNearestLookingDirection().getOpposite());
        for (Direction side : Direction.values()) {
            result = result.setValue(CONNECTIONS.get(side), connects(context.getLevel(), context.getClickedPos(),
                    side, context.getLevel().getBlockState(context.getClickedPos().relative(side))));
        }
        return result;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction side, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return state.setValue(CONNECTIONS.get(side), connects(level, pos, side, neighbor));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = CENTER;
        for (Direction side : Direction.values()) {
            if (state.getValue(CONNECTIONS.get(side))) shape = Shapes.or(shape, ARMS.get(side));
        }
        return shape;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PipeBlockEntity(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, BuildCraftBlockEntities.PIPE, PipeBlockEntity::tick);
    }
}
