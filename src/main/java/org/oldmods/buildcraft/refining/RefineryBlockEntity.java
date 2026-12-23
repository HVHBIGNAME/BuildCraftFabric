package org.oldmods.buildcraft.refining;

import java.util.Iterator;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StoragePreconditions;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.oldmods.buildcraft.energy.MjReceiver;
import org.oldmods.buildcraft.fabric.BuildCraftBlockEntities;
import org.oldmods.buildcraft.oil.BuildCraftFluids;
import org.oldmods.buildcraft.fluid.FluidBlockEntity;

public final class RefineryBlockEntity extends FluidBlockEntity implements MjReceiver {
    public static final long BUCKET_COST = 10 * MJ;
    public static final long ENERGY_CAPACITY = 50 * MJ;
    private final SingleFluidStorage fuel = SingleFluidStorage.withFixedCapacity(16 * FluidConstants.BUCKET, this::fluidChanged);
    private final Storage<FluidVariant> ports = new RefineryStorage();
    private long energy;

    public RefineryBlockEntity(BlockPos pos, BlockState state) {
        super(BuildCraftBlockEntities.REFINERY, pos, state, 16 * FluidConstants.BUCKET);
    }

    @Override public Storage<FluidVariant> storage(Direction side) { return ports; }
    public long energy() { return energy; }
    public long fuelAmount() { return fuel.amount; }

    public static void tick(Level level, BlockPos pos, BlockState state, RefineryBlockEntity refinery) {
        refinery.pushFuel();
        if (refinery.energy >= BUCKET_COST) refinery.process();
        refinery.flushFluidSync();
    }

    private void pushFuel() {
        if (fuel.amount == 0) return;
        for (Direction side : Direction.values()) {
            BlockPos target = worldPosition.relative(side);
            if (!level.hasChunkAt(target)) continue;
            Storage<FluidVariant> destination = FluidStorage.SIDED.find(level, target, side.getOpposite());
            if (destination != null) StorageUtil.move(fuel, destination, v -> v.isOf(BuildCraftFluids.FUEL), fuel.amount, null);
            if (fuel.amount == 0) return;
        }
    }

    private void process() {
        if (fuel.amount > fuel.getCapacity() - FluidConstants.BUCKET) return;
        try (Transaction tx = Transaction.openOuter()) {
            if (tank.extract(FluidVariant.of(BuildCraftFluids.OIL), FluidConstants.BUCKET, tx) != FluidConstants.BUCKET
                    || fuel.insert(FluidVariant.of(BuildCraftFluids.FUEL), FluidConstants.BUCKET, tx) != FluidConstants.BUCKET) return;
            tx.commit();
        }
        energy -= BUCKET_COST;
        setChanged();
    }

    @Override public long receivePower(long offered, Direction from, boolean redstoneEngine, boolean simulate) {
        if (offered <= 0) return 0;
        long accepted = Math.min(offered, ENERGY_CAPACITY - energy);
        if (!simulate) { energy += accepted; setChanged(); }
        return accepted;
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        fuel.writeValue(out.child("fuel"));
        out.putLong("energy", energy);
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        fuel.readValue(in.childOrEmpty("fuel"));
        if (fuel.amount < 0 || fuel.amount > fuel.getCapacity()) throw new IllegalArgumentException("Invalid stored refinery fuel amount at " + worldPosition);
        if (fuel.amount == 0) fuel.variant = FluidVariant.blank();
        energy = Math.clamp(in.getLongOr("energy", 0), 0, ENERGY_CAPACITY);
    }

    private final class RefineryStorage implements Storage<FluidVariant> {
        @Override public long insert(FluidVariant fluid, long maxAmount, TransactionContext tx) {
            StoragePreconditions.notBlankNotNegative(fluid, maxAmount);
            return fluid.isOf(BuildCraftFluids.OIL) ? tank.insert(fluid, maxAmount, tx) : 0;
        }

        @Override public long extract(FluidVariant fluid, long maxAmount, TransactionContext tx) {
            StoragePreconditions.notBlankNotNegative(fluid, maxAmount);
            return fluid.isOf(BuildCraftFluids.FUEL) ? fuel.extract(fluid, maxAmount, tx) : 0;
        }

        @Override public Iterator<StorageView<FluidVariant>> iterator() {
            return new Iterator<>() {
                private final Iterator<StorageView<FluidVariant>> input = tank.iterator();
                private final Iterator<StorageView<FluidVariant>> output = fuel.iterator();
                @Override public boolean hasNext() { return input.hasNext() || output.hasNext(); }
                @Override public StorageView<FluidVariant> next() { return input.hasNext() ? input.next() : output.next(); }
            };
        }
    }
}
