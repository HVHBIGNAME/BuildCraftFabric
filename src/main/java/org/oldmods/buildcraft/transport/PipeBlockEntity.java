package org.oldmods.buildcraft.transport;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.oldmods.buildcraft.energy.MjReceiver;
import org.oldmods.buildcraft.fabric.BuildCraftBlockEntities;

public final class PipeBlockEntity extends BlockEntity implements MjReceiver {
    private static final int MAX_PACKETS = 64;
    private final List<TravellingItem> items = new ArrayList<>();
    private final QueueSnapshot snapshots = new QueueSnapshot();
    private long syncTime;

    public PipeBlockEntity(BlockPos pos, BlockState state) { super(BuildCraftBlockEntities.PIPE, pos, state); }

    public List<TravellingItem> travellingItems() { return Collections.unmodifiableList(items); }
    public long syncTime() { return syncTime; }
    public PipeKind kind() { return ((PipeBlock) getBlockState().getBlock()).kind(); }

    public Storage<ItemVariant> storage(Direction incoming) { return new Inlet(incoming, 0.08); }

    public static void tick(Level level, BlockPos pos, BlockState state, PipeBlockEntity pipe) {
        if (pipe.items.isEmpty()) return;
        long now = level.getGameTime();
        boolean changed = false;
        for (TravellingItem item : List.copyOf(pipe.items)) {
            if (item.lastMoved >= now) continue;
            item.lastMoved = now;
            item.progress = Math.min(1, item.progress + item.speed);
            if (item.progress >= 0.5 && pipe.kind() == PipeKind.VOID) {
                pipe.items.remove(item);
                changed = true;
                continue;
            }
            if (item.progress >= 0.5 && item.outgoing == null) {
                item.outgoing = pipe.chooseExit(item);
                if (item.outgoing == null) {
                    item.progress = 0.5;
                    if (!pipe.hasUnloadedNeighbor()) pipe.eject(item);
                    continue;
                }
                changed = true;
            }
            if (item.progress >= 1 && item.outgoing != null) changed |= pipe.transfer(item);
        }
        pipe.setChanged();
        if (changed || now % 4 == 0) pipe.sync();
    }

    private boolean hasUnloadedNeighbor() {
        for (Direction direction : Direction.values()) {
            if (!level.hasChunkAt(worldPosition.relative(direction))) return true;
        }
        return false;
    }

    private Direction chooseExit(TravellingItem item) {
        List<Direction> options = new ArrayList<>();
        for (Direction side : Direction.values()) {
            if (kind() == PipeKind.IRON && side != getBlockState().getValue(BlockStateProperties.FACING)) continue;
            if (kind() == PipeKind.WOOD && side == getBlockState().getValue(BlockStateProperties.FACING)) continue;
            if (canRoute(side)) options.add(side);
        }
        if (options.size() > 1) options.remove(item.incoming);
        if (options.isEmpty()) return null;
        return options.get(level.getRandom().nextInt(options.size()));
    }

    private boolean canRoute(Direction side) {
        BlockPos target = worldPosition.relative(side);
        if (!level.hasChunkAt(target)) return false;
        if (level.getBlockEntity(target) instanceof PipeBlockEntity other) return kind().connectsTo(other.kind());
        if (kind() == PipeKind.SANDSTONE) return false;
        var storage = ItemStorage.SIDED.find(level, target, side.getOpposite());
        return storage != null && storage.supportsInsertion();
    }

    private boolean transfer(TravellingItem item) {
        BlockPos targetPos = worldPosition.relative(item.outgoing);
        if (!level.hasChunkAt(targetPos)) return false;
        Storage<ItemVariant> destination;
        if (level.getBlockEntity(targetPos) instanceof PipeBlockEntity other && kind().connectsTo(other.kind())) {
            destination = other.new Inlet(item.outgoing.getOpposite(), item.speed);
        } else if (kind() != PipeKind.SANDSTONE) {
            destination = ItemStorage.SIDED.find(level, targetPos, item.outgoing.getOpposite());
        } else {
            destination = null;
        }
        if (destination == null) {
            item.progress = 0.5;
            item.outgoing = null;
            return true;
        }
        long accepted;
        try (Transaction tx = Transaction.openOuter()) {
            accepted = destination.insert(ItemVariant.of(item.stack), item.stack.getCount(), tx);
            if (accepted > 0) {
                snapshots.updateSnapshots(tx);
                item.stack.shrink((int) accepted);
                if (item.stack.isEmpty()) items.remove(item);
                tx.commit();
            }
        }
        // A congested destination retains the packet at the pipe end; never discard overflow.
        return accepted > 0;
    }

    private void eject(TravellingItem item) {
        if (!items.remove(item)) return;
        ItemEntity dropped = new ItemEntity(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5, item.stack.copy());
        dropped.setDefaultPickUpDelay();
        level.addFreshEntity(dropped);
        sync();
    }

    @Override
    public long receivePower(long offered, Direction from, boolean redstoneEngine, boolean simulate) {
        if (level == null || level.isClientSide() || kind() != PipeKind.WOOD || offered < MJ || items.size() >= MAX_PACKETS) return 0;
        Direction sourceSide = getBlockState().getValue(BlockStateProperties.FACING);
        BlockPos source = worldPosition.relative(sourceSide);
        if (!level.hasChunkAt(source) || level.getBlockEntity(source) instanceof PipeBlockEntity) return 0;
        Storage<ItemVariant> inventory = ItemStorage.SIDED.find(level, source, sourceSide.getOpposite());
        if (inventory == null) return 0;
        try (Transaction tx = Transaction.openOuter()) {
            for (StorageView<ItemVariant> view : inventory.nonEmptyViews()) {
                ItemVariant variant = view.getResource();
                long amount = view.extract(variant, Math.min(64, offered / MJ), tx);
                if (amount <= 0) continue;
                long inserted = storage(sourceSide).insert(variant, amount, tx);
                if (inserted != amount) return 0;
                if (!simulate) tx.commit();
                return amount * MJ;
            }
        }
        return 0;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            for (TravellingItem item : List.copyOf(items)) eject(item);
        }
        super.preRemoveSideEffects(pos, state);
    }

    private void sync() {
        if (level == null || level.isClientSide()) return;
        syncTime = level.getGameTime();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        var list = out.childrenList("items");
        items.forEach(item -> item.save(list.addChild()));
        out.putLong("sync_time", syncTime);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        items.clear();
        for (ValueInput child : in.childrenListOrEmpty("items")) {
            TravellingItem item = TravellingItem.load(child);
            if (!item.stack.isEmpty()) items.add(item);
        }
        syncTime = in.getLongOr("sync_time", 0);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveWithoutMetadata(lookup); }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    private final class QueueSnapshot extends SnapshotParticipant<List<TravellingItem>> {
        @Override
        protected List<TravellingItem> createSnapshot() { return items.stream().map(TravellingItem::copy).toList(); }
        @Override
        protected void readSnapshot(List<TravellingItem> snapshot) { items.clear(); items.addAll(snapshot); }
        @Override
        protected void onFinalCommit() { setChanged(); sync(); }
    }

    private final class Inlet implements Storage<ItemVariant> {
        private final Direction incoming;
        private final double speed;

        private Inlet(Direction incoming, double speed) {
            this.incoming = incoming;
            this.speed = speed;
        }

        @Override
        public long insert(ItemVariant resource, long maxAmount, TransactionContext tx) {
            if (maxAmount < 0) throw new IllegalArgumentException("Negative insertion");
            if (resource.isBlank() || maxAmount == 0 || isRemoved() || level == null || level.isClientSide()
                    || items.size() >= MAX_PACKETS) return 0;
            if (kind() == PipeKind.IRON && incoming == getBlockState().getValue(BlockStateProperties.FACING)) return 0;
            int count = (int) Math.min(maxAmount, resource.toStack().getMaxStackSize());
            snapshots.updateSnapshots(tx);
            items.add(new TravellingItem(resource.toStack(count), incoming, kind().adjustSpeed(speed), level.getGameTime()));
            return count;
        }

        @Override
        public long extract(ItemVariant resource, long maxAmount, TransactionContext tx) { return 0; }
        @Override
        public boolean supportsExtraction() { return false; }
        @Override
        public Iterator<StorageView<ItemVariant>> iterator() { return Collections.emptyIterator(); }
    }
}
