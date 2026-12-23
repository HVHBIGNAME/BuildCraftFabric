/* Copyright (c) 2017 SpaceToad and the BuildCraft team
 * Copyright (c) 2026 OldModsPort contributors
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * See LICENSES/MPL-2.0.txt or https://mozilla.org/MPL/2.0/.
 */
package org.oldmods.buildcraft.fluid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StoragePreconditions;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.oldmods.buildcraft.fabric.BuildCraftBlockEntities;

public final class TankBlockEntity extends FluidBlockEntity {
    private final Storage<FluidVariant> columnStorage = new ColumnStorage();
    private int lastSignal;

    public TankBlockEntity(BlockPos pos, BlockState state) { super(BuildCraftBlockEntities.TANK, pos, state, 16 * FluidConstants.BUCKET); }
    @Override public Storage<FluidVariant> storage(Direction side) { return columnStorage; }
    public int comparatorSignal() { return (int) (14 * amount() / capacity()) + (amount() > 0 ? 1 : 0); }

    public static void tick(Level level, BlockPos pos, BlockState state, TankBlockEntity entity) {
        if (level.getGameTime() % 10 == 0 && !(level.getBlockEntity(pos.below()) instanceof TankBlockEntity)) entity.balanceColumn();
        int signal = entity.comparatorSignal();
        if (signal != entity.lastSignal) {
            entity.lastSignal = signal;
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
        }
        entity.flushFluidSync();
    }

    private List<TankBlockEntity> column() {
        List<TankBlockEntity> result = new ArrayList<>();
        if (level == null || isRemoved()) return result;
        BlockPos bottom = worldPosition;
        while (bottom.getY() > level.getMinY() && level.getBlockEntity(bottom.below()) instanceof TankBlockEntity) bottom = bottom.below();
        for (BlockPos pos = bottom; level.getBlockEntity(pos) instanceof TankBlockEntity entity && !entity.isRemoved(); pos = pos.above()) result.add(entity);
        return result;
    }

    private void balanceColumn() {
        List<TankBlockEntity> tanks = column();
        FluidVariant fluid = tanks.stream().filter(t -> t.amount() > 0).map(TankBlockEntity::fluid).findFirst().orElse(FluidVariant.blank());
        if (fluid.isBlank() || tanks.stream().anyMatch(t -> t.amount() > 0 && !t.fluid().equals(fluid))) return;
        if (FluidVariantAttributes.isLighterThanAir(fluid)) Collections.reverse(tanks);
        for (int target = 0; target < tanks.size(); target++) {
            for (int source = target + 1; source < tanks.size() && tanks.get(target).amount() < capacity(); source++) {
                StorageUtil.move(tanks.get(source).tank, tanks.get(target).tank, v -> v.equals(fluid), capacity(), null);
            }
        }
    }

    private final class ColumnStorage implements Storage<FluidVariant> {
        @Override
        public long insert(FluidVariant fluid, long maxAmount, TransactionContext tx) {
            StoragePreconditions.notBlankNotNegative(fluid, maxAmount);
            List<TankBlockEntity> tanks = column();
            if (tanks.stream().anyMatch(t -> t.amount() > 0 && !t.fluid().equals(fluid))) return 0;
            if (FluidVariantAttributes.isLighterThanAir(fluid)) Collections.reverse(tanks);
            long inserted = 0;
            for (TankBlockEntity entity : tanks) {
                inserted += entity.tank.insert(fluid, maxAmount - inserted, tx);
                if (inserted == maxAmount) break;
            }
            return inserted;
        }

        @Override
        public long extract(FluidVariant fluid, long maxAmount, TransactionContext tx) {
            StoragePreconditions.notBlankNotNegative(fluid, maxAmount);
            List<TankBlockEntity> tanks = column();
            if (!FluidVariantAttributes.isLighterThanAir(fluid)) Collections.reverse(tanks);
            long extracted = 0;
            for (TankBlockEntity entity : tanks) {
                extracted += entity.tank.extract(fluid, maxAmount - extracted, tx);
                if (extracted == maxAmount) break;
            }
            return extracted;
        }

        @Override
        public Iterator<StorageView<FluidVariant>> iterator() {
            List<TankBlockEntity> tanks = column();
            FluidVariant fluid = tanks.stream().filter(t -> t.amount() > 0).map(TankBlockEntity::fluid).findFirst().orElse(FluidVariant.blank());
            if (!FluidVariantAttributes.isLighterThanAir(fluid)) Collections.reverse(tanks);
            return tanks.stream().map(t -> (StorageView<FluidVariant>) t.tank).iterator();
        }
    }
}
