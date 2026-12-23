package org.oldmods.buildcraft.fluid;

import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import org.oldmods.buildcraft.fabric.BuildCraftBlockEntities;
import org.oldmods.buildcraft.transport.PipeBlock;
import org.oldmods.buildcraft.transport.PipeKind;

public final class FluidPipeBlock extends PipeBlock {
    public FluidPipeBlock(PipeKind kind, Properties properties) { super(kind, properties); }
    @Override public boolean carriesFluids() { return true; }
    @Override public boolean connects(LevelReader level, BlockPos pos, Direction side, BlockState neighbor) {
        if (neighbor.getBlock() instanceof PipeBlock pipe) return pipe.carriesFluids() && kind().connectsTo(pipe.kind());
        return kind() != PipeKind.SANDSTONE && level instanceof Level world && world.hasChunkAt(pos.relative(side))
                && FluidStorage.SIDED.find(world, pos.relative(side), side.getOpposite()) != null;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new FluidPipeBlockEntity(pos, state); }
    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) { return FluidInteractions.use(level, pos, player, hand, hit); }
    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) { return FluidInteractions.preserveContents(super.getDrops(state, params), params); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, BuildCraftBlockEntities.FLUID_PIPE, FluidPipeBlockEntity::tick);
    }
}
