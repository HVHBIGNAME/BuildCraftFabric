package org.oldmods.buildcraft.fluid;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public abstract class FluidBlockEntity extends BlockEntity {
    protected final SingleFluidStorage tank;
    private boolean needsSync;

    protected FluidBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, long capacity) {
        super(type, pos, state);
        tank = SingleFluidStorage.withFixedCapacity(capacity, this::fluidChanged);
    }

    public abstract Storage<FluidVariant> storage(Direction side);
    public final FluidVariant fluid() { return tank.variant; }
    public final long amount() { return tank.amount; }
    public final long capacity() { return tank.getCapacity(); }

    protected void fluidChanged() {
        setChanged();
        needsSync = true;
    }

    protected final void flushFluidSync() {
        if (needsSync && level != null && !level.isClientSide()) {
            needsSync = false;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        tank.writeValue(out.child("fluid"));
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        tank.readValue(in.childOrEmpty("fluid"));
        if (tank.amount < 0 || tank.amount > tank.getCapacity()) throw new IllegalArgumentException("Invalid stored fluid amount at " + worldPosition);
        if (tank.amount == 0) tank.variant = FluidVariant.blank();
        needsSync = true;
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveWithoutMetadata(lookup); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
