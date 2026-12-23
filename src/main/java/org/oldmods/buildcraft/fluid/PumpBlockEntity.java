/* Copyright (c) 2017 SpaceToad and the BuildCraft team
 * Copyright (c) 2026 OldModsPort contributors
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * See LICENSES/MPL-2.0.txt or https://mozilla.org/MPL/2.0/.
 */
package org.oldmods.buildcraft.fluid;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.oldmods.buildcraft.energy.MjReceiver;
import org.oldmods.buildcraft.fabric.BuildCraftBlockEntities;

public final class PumpBlockEntity extends FluidBlockEntity implements MjReceiver {
    public static final long BUCKET_COST = 10 * MJ;
    public static final long ENERGY_CAPACITY = 50 * MJ;
    private static final int SEARCH_BUDGET = 128;
    private static final int MAX_VISITED = 32768;
    private static final Direction[] SEARCH_DIRECTIONS = {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private final Storage<FluidVariant> output = new OutputOnlyFluidStorage(tank);
    private final ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
    private final ArrayDeque<BlockPos> sources = new ArrayDeque<>();
    private final Map<BlockPos, BlockPos> parents = new HashMap<>();
    private BlockPos root;
    private Fluid searchedFluid = Fluids.EMPTY;
    private long energy;
    private long retryAt;
    private boolean searching;
    private int tubeLength;

    public PumpBlockEntity(BlockPos pos, BlockState state) { super(BuildCraftBlockEntities.PUMP, pos, state, 16 * FluidConstants.BUCKET); }
    @Override public Storage<FluidVariant> storage(Direction side) { return output; }
    public long energy() { return energy; }
    public int tubeLength() { return tubeLength; }

    public static void tick(Level level, BlockPos pos, BlockState state, PumpBlockEntity pump) {
        pump.push();
        if (pump.searching) pump.scanBatch();
        if (pump.energy >= BUCKET_COST && pump.amount() <= pump.capacity() / 2) pump.pump();
        pump.flushFluidSync();
    }

    private void push() {
        if (amount() == 0) return;
        long remaining = FluidConstants.BUCKET;
        for (Direction side : Direction.values()) {
            BlockPos target = worldPosition.relative(side);
            if (!level.hasChunkAt(target)) continue;
            var destination = FluidStorage.SIDED.find(level, target, side.getOpposite());
            remaining -= StorageUtil.move(tank, destination, v -> true, remaining, null);
            if (remaining == 0) break;
        }
    }

    private void beginSearch() {
        frontier.clear(); sources.clear(); parents.clear();
        root = null;
        retryAt = level.getGameTime() + 30;
        int length = 0;
        for (BlockPos pos = worldPosition.below(); pos.getY() >= level.getMinY() && length < 512; pos = pos.below()) {
            if (!level.hasChunkAt(pos)) break;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof LiquidBlock && !state.getFluidState().isEmpty()) {
                Fluid fluid = state.getFluidState().getType();
                searchedFluid = fluid instanceof FlowingFluid flowing ? flowing.getSource() : fluid;
                if (amount() > 0 && !fluid().isOf(searchedFluid)) break;
                root = pos;
                frontier.add(pos);
                parents.put(pos, null);
                if (state.getFluidState().isSource()) sources.add(pos);
                searching = true;
                break;
            }
            if (!state.isAir()) break;
            length++;
        }
        int newLength = root == null ? 0 : worldPosition.getY() - root.getY() - 1;
        if (tubeLength != newLength) { tubeLength = newLength; fluidChanged(); }
    }

    private void scanBatch() {
        for (int count = 0; count < SEARCH_BUDGET && !frontier.isEmpty(); count++) {
            BlockPos pos = frontier.removeFirst();
            for (Direction side : SEARCH_DIRECTIONS) {
                BlockPos next = pos.relative(side);
                if (parents.containsKey(next) || next.distSqr(root) > 64 * 64 || !level.hasChunkAt(next)) continue;
                BlockState state = level.getBlockState(next);
                if (!(state.getBlock() instanceof LiquidBlock) || !state.getFluidState().getType().isSame(searchedFluid)) continue;
                parents.put(next, pos);
                frontier.addLast(next);
                if (state.getFluidState().isSource()) sources.addLast(next);
                if (parents.size() >= MAX_VISITED) { frontier.clear(); break; }
            }
        }
        if (frontier.isEmpty()) searching = false;
    }

    private void pump() {
        if (searching) return;
        if (sources.isEmpty()) {
            if (level.getGameTime() >= retryAt) beginSearch();
            return;
        }
        BlockPos source = sources.peekLast();
        if (!validPath(source)) {
            sources.clear();
            retryAt = level.getGameTime() + 30;
            return;
        }
        BlockState state = level.getBlockState(source);
        if (!state.getFluidState().isSource()) { sources.removeLast(); return; }
        boolean renewable = infiniteWater(source);
        try (Transaction tx = Transaction.openOuter()) {
            if (tank.insert(FluidVariant.of(searchedFluid), FluidConstants.BUCKET, tx) != FluidConstants.BUCKET) return;
            if (!renewable && !level.setBlock(source, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)) return;
            tx.commit();
        }
        energy -= BUCKET_COST;
        setChanged();
        if (!renewable) { sources.removeLast(); parents.remove(source); }
    }

    private boolean validPath(BlockPos source) {
        if (root == null || !parents.containsKey(source)) return false;
        for (BlockPos pos = source; pos != null; pos = parents.get(pos)) {
            if (!level.hasChunkAt(pos)) return false;
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof LiquidBlock) || !state.getFluidState().getType().isSame(searchedFluid)) return false;
        }
        for (BlockPos pos = worldPosition.below(); pos.getY() > root.getY(); pos = pos.below()) {
            if (!level.getBlockState(pos).isAir()) return false;
        }
        return true;
    }

    private boolean infiniteWater(BlockPos pos) {
        if (!searchedFluid.isSame(Fluids.WATER)) return false;
        int sources = 0;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos next = pos.relative(direction);
            if (level.hasChunkAt(next) && level.getFluidState(next).isSourceOfType(Fluids.WATER)) sources++;
        }
        BlockState below = level.getBlockState(pos.below());
        return sources >= 2 && (below.isSolid() || below.getFluidState().isSourceOfType(Fluids.WATER));
    }

    @Override
    public long receivePower(long offered, Direction from, boolean redstoneEngine, boolean simulate) {
        if (offered <= 0) return 0;
        long accepted = Math.min(offered, ENERGY_CAPACITY - energy);
        if (!simulate) { energy += accepted; setChanged(); }
        return accepted;
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putLong("energy", energy);
        out.putInt("tube_length", tubeLength);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        energy = Math.clamp(in.getLongOr("energy", 0), 0, ENERGY_CAPACITY);
        tubeLength = Math.clamp(in.getIntOr("tube_length", 0), 0, 512);
        frontier.clear(); sources.clear(); parents.clear(); root = null; searching = false; retryAt = 0;
    }
}
