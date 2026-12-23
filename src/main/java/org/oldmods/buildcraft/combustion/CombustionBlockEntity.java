package org.oldmods.buildcraft.combustion;

import java.util.Iterator;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StoragePreconditions;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.oldmods.buildcraft.energy.MjReceiver;
import org.oldmods.buildcraft.fabric.BuildCraftBlockEntities;
import org.oldmods.buildcraft.fluid.FluidBlockEntity;
import org.oldmods.buildcraft.oil.BuildCraftFluids;

public final class CombustionBlockEntity extends FluidBlockEntity implements MjReceiver {
    public static final long ENERGY_CAPACITY = 1000 * MJ;
    private static final long BUCKET = FluidConstants.BUCKET;
    private static final long FUEL_PER_TICK = BUCKET / 100;
    private final SingleFluidStorage coolant = SingleFluidStorage.withFixedCapacity(4 * BUCKET, this::fluidChanged);
    private final Storage<FluidVariant> sidedStorage = new CombinedStorage();
    private long energy;
    private long integral;
    private double heat = 20;
    private double piston;
    private int pistonPart;

    public CombustionBlockEntity(BlockPos pos, BlockState state) {
        super(BuildCraftBlockEntities.COMBUSTION_ENGINE, pos, state, 16 * BUCKET);
    }

    public Storage<FluidVariant> storage(Direction side) { return sidedStorage; }
    public long energy() { return energy; }
    public long fuelAmount() { return fuel().amount; }
    public long coolantAmount() { return coolant.amount; }
    public double heat() { return heat; }
    public long energyCapacity() { return ENERGY_CAPACITY; }

    private SingleFluidStorage fuel() { return tank; }

    public static void tick(Level level, BlockPos pos, BlockState state, CombustionBlockEntity entity) {
        if (!level.isClientSide()) entity.serverTick();
    }

    private void serverTick() {
        boolean powered = level.hasNeighborSignal(worldPosition);
        cool();
        if (powered && fuel().amount >= FUEL_PER_TICK && heat < 250) {
            long used;
            try (Transaction tx = Transaction.openOuter()) {
                used = fuel().extract(fuel().variant, FUEL_PER_TICK, tx);
                tx.commit();
            }
            if (used > 0) {
                double multiplier = fuel().variant.isOf(Fluids.LAVA) ? 1.0
                        : fuel().variant.isOf(BuildCraftFluids.FUEL) ? 1.25 : 0.8;
                heat = Math.min(250, heat + multiplier * 2.3 * used / FUEL_PER_TICK);
                long error = 3 * energyCapacity() / 8 - energy;
                long limit = (MJ - MJ / 3) * 20;
                integral = Math.clamp(integral + error, -limit, limit);
                energy = Math.min(energyCapacity(), energy + Math.clamp(error + integral / 20, MJ / 3, MJ));
            }
        } else {
            heat = Math.max(20, heat - 0.15);
            energy = Math.max(0, energy - MJ);
        }

        Direction output = getBlockState().getValue(BlockStateProperties.FACING);
        BlockPos target = worldPosition.relative(output);
        MjReceiver receiver = level.hasChunkAt(target) && level.getBlockEntity(target) instanceof MjReceiver found ? found : null;
        long offered = Math.min(energy, 100 * MJ);
        if (pistonPart == 0 && powered && receiver != null
                && receiver.receivePower(offered, output.getOpposite(), false, true) > 0) pistonPart = 1;
        if (pistonPart != 0) {
            int stage = stage();
            piston += switch (stage) { case 0 -> 0.02; case 1 -> 0.04; case 2 -> 0.08; case 3 -> 0.12; default -> 0; };
            if (piston > 0.5 && pistonPart == 1) {
                pistonPart = 2;
                if (receiver != null) energy -= receiver.receivePower(offered, output.getOpposite(), false, false);
            }
            if (piston >= 1) { piston = 0; pistonPart = 0; }
        }
        int stroke = Math.min(4, (int) Math.round((piston <= 0.5 ? piston : 1 - piston) * 8));
        BlockState next = getBlockState().setValue(CombustionBlock.STAGE, stage()).setValue(CombustionBlock.STROKE, stroke);
        if (next != getBlockState()) level.setBlock(worldPosition, next, Block.UPDATE_CLIENTS);
        setChanged();
    }

    private void cool() {
        if (coolant.amount == 0) return;
        long used;
        try (Transaction tx = Transaction.openOuter()) {
            used = coolant.extract(coolant.variant, Math.min(coolant.amount, BUCKET / 200), tx);
            tx.commit();
        }
        heat = Math.max(20, heat - 3.0 * used / (BUCKET / 200));
    }

    private int stage() {
        double fraction = (heat - 20) / 230;
        return fraction < .25 ? 0 : fraction < .5 ? 1 : fraction < .75 ? 2 : fraction < .85 ? 3 : 4;
    }

    @Override
    public long receivePower(long offered, Direction from, boolean redstoneEngine, boolean simulate) { return 0; }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        // The inherited tank stores fuel; the second tank stores coolant.
        coolant.writeValue(out.child("coolant"));
        out.putLong("energy", energy);
        out.putLong("integral", integral);
        out.putDouble("heat", heat);
        out.putDouble("piston", piston);
        out.putInt("piston_part", pistonPart);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        coolant.readValue(in.childOrEmpty("coolant"));
        energy = Math.clamp(in.getLongOr("energy", 0), 0, energyCapacity());
        integral = in.getLongOr("integral", 0);
        heat = Math.clamp(in.getDoubleOr("heat", 20), 20, 250);
        piston = Math.clamp(in.getDoubleOr("piston", 0), 0, 1);
        pistonPart = Math.clamp(in.getIntOr("piston_part", 0), 0, 2);
    }

    private boolean isFuel(FluidVariant variant) {
        return variant.isOf(Fluids.LAVA) || variant.isOf(BuildCraftFluids.OIL) || variant.isOf(BuildCraftFluids.FUEL);
    }

    private final class CombinedStorage implements Storage<FluidVariant> {
        @Override public long insert(FluidVariant variant, long max, TransactionContext tx) {
            StoragePreconditions.notBlankNotNegative(variant, max);
            return variant.isOf(Fluids.WATER) ? coolant.insert(variant, max, tx)
                    : isFuel(variant) ? fuel().insert(variant, max, tx) : 0;
        }
        @Override public long extract(FluidVariant variant, long max, TransactionContext tx) {
            StoragePreconditions.notBlankNotNegative(variant, max);
            return variant.isOf(Fluids.WATER) ? coolant.extract(variant, max, tx)
                    : isFuel(variant) ? fuel().extract(variant, max, tx) : 0;
        }
        @Override public Iterator<StorageView<FluidVariant>> iterator() {
            Iterator<StorageView<FluidVariant>> a = fuel().iterator();
            Iterator<StorageView<FluidVariant>> b = coolant.iterator();
            return new Iterator<>() {
                public boolean hasNext() { return a.hasNext() || b.hasNext(); }
                public StorageView<FluidVariant> next() { return a.hasNext() ? a.next() : b.next(); }
            };
        }
    }
}
