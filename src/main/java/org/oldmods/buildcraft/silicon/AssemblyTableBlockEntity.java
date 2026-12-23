package org.oldmods.buildcraft.silicon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.oldmods.buildcraft.energy.MjReceiver;
import org.oldmods.buildcraft.fabric.BuildCraftBlockEntities;

/** Inventory and persisted job state for the laser-driven assembly table. */
public final class AssemblyTableBlockEntity extends BaseContainerBlockEntity implements MjReceiver {
    public static final int INPUT_SLOTS = 4;
    public static final int OUTPUT_SLOT = 4;
    public static final int SLOTS = 5;
    public static final long CAPACITY = 10_000 * MJ;
    public static final long JOB_COST = 100 * MJ;
    public static final int JOB_TICKS = 20;

    private NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private long energy;
    private int progress;
    private ItemStack queuedOutput = ItemStack.EMPTY;

    public AssemblyTableBlockEntity(BlockPos pos, BlockState state) {
        super(BuildCraftBlockEntities.ASSEMBLY_TABLE, pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AssemblyTableBlockEntity table) {
        if (level.getGameTime() % 4 == 0) table.tryQueue();
        if (table.progress > 0) table.progress = Math.max(0, table.progress - 1);
        if (table.progress == 0 && !table.queuedOutput.isEmpty()) table.finishJob();
    }

    private void tryQueue() {
        if (!queuedOutput.isEmpty() || progress > 0 || items.get(OUTPUT_SLOT).getCount() >= 64) return;
        ItemStack first = items.get(0);
        if (first.isEmpty() || energy < JOB_COST) return;
        ItemStack output = first.copyWithCount(1);
        for (int slot = 0; slot < INPUT_SLOTS; slot++) {
            if (!items.get(slot).isEmpty()) items.get(slot).shrink(1);
        }
        energy -= JOB_COST;
        queuedOutput = output;
        progress = JOB_TICKS;
        setChanged();
    }

    private void finishJob() {
        ItemStack output = items.get(OUTPUT_SLOT);
        if (!output.isEmpty() && !ItemStack.isSameItemSameComponents(output, queuedOutput)) return;
        if (output.isEmpty()) items.set(OUTPUT_SLOT, queuedOutput);
        else output.grow(queuedOutput.getCount());
        queuedOutput = ItemStack.EMPTY;
        setChanged();
    }

    public int progress() { return progress; }
    public boolean hasQueuedJob() { return !queuedOutput.isEmpty() || progress > 0; }
    public long energy() { return energy; }

    @Override public long receivePower(long offered, Direction from, boolean redstoneEngine, boolean simulate) {
        if (redstoneEngine || offered <= 0) return 0;
        long accepted = Math.min(offered, CAPACITY - energy);
        if (!simulate && accepted > 0) { energy += accepted; setChanged(); }
        return accepted;
    }

    @Override public int getContainerSize() { return SLOTS; }
    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override protected void setItems(NonNullList<ItemStack> items) { this.items = items; }
    @Override protected Component getDefaultName() { return Component.translatable("block.buildcraft.assembly_table"); }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) { return ChestMenu.threeRows(id, inventory, this); }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            Containers.dropContents(level, worldPosition, this);
            if (!queuedOutput.isEmpty()) Containers.dropItemStack(level, worldPosition.getX() + .5, worldPosition.getY() + .5,
                    worldPosition.getZ() + .5, queuedOutput);
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        ContainerHelper.saveAllItems(out, items);
        out.putLong("energy", energy);
        out.putInt("progress", progress);
        if (!queuedOutput.isEmpty()) out.store("queued_output", ItemStack.CODEC, queuedOutput);
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(in, items);
        energy = Math.clamp(in.getLongOr("energy", 0), 0, CAPACITY);
        progress = Math.clamp(in.getIntOr("progress", 0), 0, JOB_TICKS);
        queuedOutput = in.read("queued_output", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }
}
