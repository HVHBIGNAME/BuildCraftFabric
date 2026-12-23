/* Copyright (c) 2017 SpaceToad and the BuildCraft team
 * Copyright (c) 2026 OldModsPort contributors
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * See LICENSES/MPL-2.0.txt or https://mozilla.org/MPL/2.0/.
 */
package org.oldmods.buildcraft.fluid;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.oldmods.buildcraft.energy.MjReceiver;
import org.oldmods.buildcraft.fabric.BuildCraftBlockEntities;
import org.oldmods.buildcraft.transport.PipeKind;

public final class FluidPipeBlockEntity extends FluidBlockEntity implements MjReceiver {
    public static final long MILLIBUCKET = FluidConstants.BUCKET / 1000;
    private final long[] inputUntil = new long[6];
    private long readyAt;
    private int nextOutput;
    private final RoutingSnapshot routingSnapshot = new RoutingSnapshot();

    public FluidPipeBlockEntity(BlockPos pos, BlockState state) { super(BuildCraftBlockEntities.FLUID_PIPE, pos, state, FluidConstants.BUCKET); }
    public PipeKind kind() { return ((FluidPipeBlock) getBlockState().getBlock()).kind(); }
    public long flowRate() {
        return MILLIBUCKET * switch (kind()) { case WOOD, COBBLESTONE -> 10; case STONE, SANDSTONE -> 20; case IRON -> 40; case GOLD, VOID -> 80; };
    }
    @Override public Storage<FluidVariant> storage(Direction side) { return new Port(side == null ? Direction.UP : side); }

    public static void tick(Level level, BlockPos pos, BlockState state, FluidPipeBlockEntity pipe) {
        if (pipe.amount() > 0 && level.getGameTime() >= pipe.readyAt) pipe.push();
        pipe.flushFluidSync();
    }

    private void push() {
        long budget = Math.min(flowRate(), amount());
        if (kind() == PipeKind.VOID) {
            try (Transaction tx = Transaction.openOuter()) { tank.extract(fluid(), budget, tx); tx.commit(); }
            return;
        }
        List<Direction> outputs = new ArrayList<>();
        Direction facing = getBlockState().getValue(BlockStateProperties.FACING);
        for (int offset = 0; offset < 6; offset++) {
            Direction side = Direction.values()[(nextOutput + offset) % 6];
            if (inputUntil[side.ordinal()] > level.getGameTime()) continue;
            if (kind() == PipeKind.IRON && side != facing || kind() == PipeKind.WOOD && side == facing) continue;
            if (destination(side) != null) outputs.add(side);
        }
        long share = outputs.isEmpty() ? 0 : Math.max(1, budget / outputs.size());
        for (Direction side : outputs) {
            if (budget == 0) break;
            long moved = StorageUtil.move(tank, destination(side), v -> true, Math.min(share, budget), null);
            budget -= moved;
        }
        nextOutput = (nextOutput + 1) % 6;
    }

    private Storage<FluidVariant> destination(Direction side) {
        BlockPos target = worldPosition.relative(side);
        if (!level.hasChunkAt(target)) return null;
        if (level.getBlockEntity(target) instanceof FluidPipeBlockEntity other) {
            return kind().connectsTo(other.kind()) ? other.storage(side.getOpposite()) : null;
        }
        if (kind() == PipeKind.SANDSTONE) return null;
        var storage = FluidStorage.SIDED.find(level, target, side.getOpposite());
        return storage != null && storage.supportsInsertion() ? storage : null;
    }

    @Override
    public long receivePower(long offered, Direction from, boolean redstoneEngine, boolean simulate) {
        if (kind() != PipeKind.WOOD || level == null || level.isClientSide() || offered < 1000 || amount() >= capacity()) return 0;
        Direction side = getBlockState().getValue(BlockStateProperties.FACING);
        BlockPos sourcePos = worldPosition.relative(side);
        if (!level.hasChunkAt(sourcePos) || level.getBlockEntity(sourcePos) instanceof FluidPipeBlockEntity) return 0;
        var source = FluidStorage.SIDED.find(level, sourcePos, side.getOpposite());
        if (source == null) return 0;
        // Charge per millibucket, rounded up for Fabric's sub-millibucket units.
        long max = Math.min(offered / 1000, (capacity() - amount()) / MILLIBUCKET) * MILLIBUCKET;
        try (Transaction tx = Transaction.openOuter()) {
            long moved = StorageUtil.move(source, storage(side), v -> true, max, tx);
            if (!simulate) tx.commit();
            return (moved + MILLIBUCKET - 1) / MILLIBUCKET * 1000;
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putLong("ready_at", readyAt);
        out.putInt("next_output", nextOutput);
        var inputs = out.child("input_until");
        for (Direction side : Direction.values()) inputs.putLong(side.getSerializedName(), inputUntil[side.ordinal()]);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        readyAt = in.getLongOr("ready_at", 0);
        nextOutput = Math.floorMod(in.getIntOr("next_output", 0), 6);
        var inputs = in.childOrEmpty("input_until");
        for (Direction side : Direction.values()) inputUntil[side.ordinal()] = inputs.getLongOr(side.getSerializedName(), 0);
    }

    private record RoutingState(long readyAt, long[] inputUntil) { }
    private final class RoutingSnapshot extends SnapshotParticipant<RoutingState> {
        @Override protected RoutingState createSnapshot() { return new RoutingState(readyAt, inputUntil.clone()); }
        @Override protected void readSnapshot(RoutingState snapshot) {
            readyAt = snapshot.readyAt();
            System.arraycopy(snapshot.inputUntil(), 0, inputUntil, 0, 6);
        }
    }

    private final class Port implements Storage<FluidVariant> {
        private final Direction side;
        private Port(Direction side) { this.side = side; }
        @Override
        public long insert(FluidVariant fluid, long max, TransactionContext tx) {
            if (level == null || level.isClientSide() || isRemoved()) return 0;
            boolean wasEmpty = amount() == 0;
            long accepted = tank.insert(fluid, max, tx);
            if (accepted > 0) {
                routingSnapshot.updateSnapshots(tx);
                inputUntil[side.ordinal()] = level.getGameTime() + 60;
                if (wasEmpty) readyAt = level.getGameTime() + (kind() == PipeKind.GOLD ? 2 : 10);
            }
            return accepted;
        }
        @Override public long extract(FluidVariant fluid, long max, TransactionContext tx) { return tank.extract(fluid, max, tx); }
        @Override public Iterator<StorageView<FluidVariant>> iterator() { return tank.iterator(); }
    }
}
