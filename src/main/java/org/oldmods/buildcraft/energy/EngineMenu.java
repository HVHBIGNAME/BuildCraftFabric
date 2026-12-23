package org.oldmods.buildcraft.energy;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import org.oldmods.buildcraft.fabric.BuildCraftMenus;

public final class EngineMenu extends AbstractContainerMenu {
    private final Container fuel;
    private final ContainerData data;

    public EngineMenu(int id, Inventory inventory) { this(id, inventory, new SimpleContainer(1), new SimpleContainerData(4)); }

    public EngineMenu(int id, Inventory inventory, Container fuel, ContainerData data) {
        super(BuildCraftMenus.ENGINE, id);
        this.fuel = fuel;
        this.data = data;
        addSlot(new Slot(fuel, 0, 44, 35) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.has(DataComponents.COOKING_FUEL) && fuel.canPlaceItem(0, stack); }
        });
        addStandardInventorySlots(inventory, 8, 84);
        addDataSlots(data);
    }

    public int energyMj() { return data.get(0); }
    public int temperature() { return data.get(1); }
    public int fuelPercent() { return data.get(3) == 0 ? 0 : (int) (100L * data.get(2) / data.get(3)); }

    @Override public boolean stillValid(Player player) { return fuel.stillValid(player); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index == 0) {
            if (!moveItemStackTo(stack, 1, 37, true)) return ItemStack.EMPTY;
        } else if (!slots.getFirst().mayPlace(stack) || !moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
