package org.oldmods.buildcraft.power;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.oldmods.buildcraft.energy.MjReceiver;
import org.oldmods.buildcraft.fabric.BuildCraftBlockEntities;

public final class PowerPipeBlockEntity extends BlockEntity implements MjReceiver {
    private final long[] inputUntil = new long[6];
    private long energy;
    private int nextOutput;

    public PowerPipeBlockEntity(BlockPos pos, BlockState state) { super(BuildCraftBlockEntities.POWER_PIPE, pos, state); }
    public PowerKind kind() { return ((PowerPipeBlock) getBlockState().getBlock()).powerKind(); }
    public long energy() { return energy; }
    public long capacity() { return kind().capacity(); }
    public long transferLimit() { return kind().transferLimit(); }

    public static void tick(Level level, BlockPos pos, BlockState state, PowerPipeBlockEntity pipe) {
        if (level.isClientSide() || pipe.energy == 0) return;
        long budget = Math.min(pipe.energy, pipe.transferLimit());
        Direction facing = state.getValue(BlockStateProperties.FACING);
        for (int i = 0; i < 6 && budget > 0; i++) {
            Direction side = Direction.values()[(pipe.nextOutput + i) % 6];
            if (pipe.inputUntil[side.ordinal()] > level.getGameTime()) continue;
            if (pipe.kind() == PowerKind.IRON && side != facing) continue;
            BlockPos target = pos.relative(side);
            if (!level.hasChunkAt(target)) continue;
            if (!(level.getBlockEntity(target) instanceof MjReceiver receiver)) continue;
            if (receiver instanceof PowerPipeBlockEntity other
                    && !pipe.kind().connectsTo(other.kind())) continue;
            long accepted = receiver.receivePower(budget, side.getOpposite(), false, true);
            if (accepted <= 0) continue;
            accepted = Math.min(accepted, budget);
            long committed = receiver.receivePower(accepted, side.getOpposite(), false, false);
            long moved = Math.min(committed, pipe.energy);
            pipe.energy -= moved;
            budget -= moved;
            if (receiver instanceof PowerPipeBlockEntity other) {
                other.inputUntil[side.getOpposite().ordinal()] = level.getGameTime() + 60;
            }
        }
        pipe.nextOutput = (pipe.nextOutput + 1) % 6;
        pipe.setChanged();
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
    }

    @Override
    public long receivePower(long offered, Direction from, boolean redstoneEngine, boolean simulate) {
        if (level == null || level.isClientSide() || offered <= 0 || from == null) return 0;
        Direction facing = getBlockState().getValue(BlockStateProperties.FACING);
        if (kind() == PowerKind.IRON && from == facing) return 0;
        long accepted = Math.min(Math.min(offered, transferLimit()), capacity() - energy);
        if (!simulate && accepted > 0) {
            energy += accepted;
            inputUntil[from.ordinal()] = level.getGameTime() + 60;
            setChanged();
        }
        return accepted;
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putLong("energy", energy);
        out.putInt("next_output", nextOutput);
        var inputs = out.child("input_until");
        for (Direction side : Direction.values()) inputs.putLong(side.getSerializedName(), inputUntil[side.ordinal()]);
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        energy = Math.clamp(in.getLongOr("energy", 0), 0, capacity());
        nextOutput = Math.floorMod(in.getIntOr("next_output", 0), 6);
        var inputs = in.childOrEmpty("input_until");
        for (Direction side : Direction.values()) inputUntil[side.ordinal()] = inputs.getLongOr(side.getSerializedName(), 0);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveWithoutMetadata(lookup); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
