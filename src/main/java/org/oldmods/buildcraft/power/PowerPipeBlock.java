package org.oldmods.buildcraft.power;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.oldmods.buildcraft.energy.MjReceiver;
import org.oldmods.buildcraft.fabric.BuildCraftBlockEntities;
import org.oldmods.buildcraft.transport.PipeBlock;

public final class PowerPipeBlock extends PipeBlock {
    private final PowerKind powerKind;

    public PowerPipeBlock(PowerKind kind, Properties properties) {
        super(org.oldmods.buildcraft.transport.PipeKind.WOOD, properties);
        powerKind = kind;
    }

    public PowerKind powerKind() { return powerKind; }
    @Override public boolean carriesPower() { return true; }

    @Override
    public boolean connects(LevelReader level, BlockPos pos, Direction side, BlockState neighbor) {
        // Power endpoints do not expose Fabric storage; their block entity is the endpoint API.
        if (neighbor.getBlock() instanceof PowerPipeBlock pipe) return powerKind.connectsTo(pipe.powerKind);
        return level.getBlockEntity(pos.relative(side)) instanceof MjReceiver;
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PowerPipeBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(net.minecraft.world.level.Level level,
            BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, BuildCraftBlockEntities.POWER_PIPE, PowerPipeBlockEntity::tick);
    }
}
