package org.oldmods.buildcraft.builders2;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.oldmods.buildcraft.energy.MjReceiver;

abstract class Builders2MachineBlockEntity extends BaseContainerBlockEntity implements MjReceiver {
    static final int SLOTS = 27;
    static final long CAPACITY = 10_000 * MJ;
    static final long ACTION_COST = 100 * MJ;

    private NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private long energy;

    Builders2MachineBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos,
                                BlockState state) { super(type, pos, state); }

    public final long energy() { return energy; }

    @Override public final long receivePower(long offered, Direction from, boolean redstoneEngine, boolean simulate) {
        if (redstoneEngine || offered <= 0) return 0;
        long accepted = Math.min(offered, CAPACITY - energy);
        if (!simulate && accepted > 0) { energy += accepted; setChanged(); }
        return accepted;
    }

    final boolean spendActionEnergy() {
        if (energy < ACTION_COST) return false;
        energy -= ACTION_COST;
        setChanged();
        return true;
    }

    final void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override public int getContainerSize() { return SLOTS; }
    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override protected void setItems(NonNullList<ItemStack> items) { this.items = items; }
    @Override protected Component getDefaultName() { return Component.translatable("block.buildcraft.builders2_machine"); }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) { return ChestMenu.threeRows(id, inventory, this); }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        ContainerHelper.saveAllItems(out, items);
        out.putLong("energy", energy);
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(in, items);
        energy = Math.clamp(in.getLongOr("energy", 0), 0, CAPACITY);
    }
}
