package org.oldmods.buildcraft.fluid;

import java.util.Iterator;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;

public record OutputOnlyFluidStorage(Storage<FluidVariant> delegate) implements Storage<FluidVariant> {
    @Override public boolean supportsInsertion() { return false; }
    @Override public long insert(FluidVariant fluid, long maxAmount, TransactionContext transaction) { return 0; }
    @Override public long extract(FluidVariant fluid, long maxAmount, TransactionContext transaction) { return delegate.extract(fluid, maxAmount, transaction); }
    @Override public Iterator<StorageView<FluidVariant>> iterator() { return delegate.iterator(); }
}
