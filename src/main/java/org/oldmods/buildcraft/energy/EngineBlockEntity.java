/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 * Copyright (c) 2026 OldModsPort contributors
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * See LICENSES/MPL-2.0.txt or https://mozilla.org/MPL/2.0/.
 */
package org.oldmods.buildcraft.energy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;

import org.oldmods.buildcraft.fabric.BuildCraftBlockEntities;

public final class EngineBlockEntity extends BaseContainerBlockEntity implements MjReceiver {
    private NonNullList<ItemStack> fuel = NonNullList.withSize(1, ItemStack.EMPTY);
    private long energy;
    private long integral;
    private double heat = 20;
    private int burnTime;
    private int totalBurnTime;
    private double piston;
    private int pistonPart;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> (int) (energy / MJ);
                case 1 -> (int) heat;
                case 2 -> burnTime;
                case 3 -> totalBurnTime;
                default -> throw new IndexOutOfBoundsException(index);
            };
        }
        @Override public void set(int index, int value) { }
        @Override public int getCount() { return 4; }
    };

    public EngineBlockEntity(BlockPos pos, BlockState state) { super(BuildCraftBlockEntities.ENGINE, pos, state); }
    public boolean redstone() { return ((EngineBlock) getBlockState().getBlock()).isRedstoneEngine(); }
    public long energy() { return energy; }
    public int burnTime() { return burnTime; }
    public long capacity() { return (redstone() ? 1 : 1000) * MJ; }

    public static void tick(Level level, BlockPos pos, BlockState state, EngineBlockEntity engine) {
        engine.serverTick((ServerLevel) level);
    }

    private void serverTick(ServerLevel world) {
        boolean powered = world.hasNeighborSignal(worldPosition);
        if (!powered) energy = Math.max(0, energy - MJ);
        if (redstone()) {
            heat = Math.max(20, heat - 0.2);
            if (powered) {
                energy = MJ;
                if (world.getGameTime() % 16 == 0 && heat < 204) heat += 4;
            } else energy = 0;
        } else {
            heat = 20 + 230.0 * energy / capacity();
            if (burnTime > 0) {
                burnTime--;
                if (stage() < 4) {
                    long error = 3 * capacity() / 8 - energy;
                    long limit = (MJ - MJ / 3) * 20;
                    integral = Math.clamp(integral + error, -limit, limit);
                    energy = Math.min(capacity(), energy + Math.clamp(error + integral / 20, MJ / 3, MJ));
                }
            }
            if (powered && burnTime == 0 && stage() < 4) burnFuel(world);
        }

        Direction output = getBlockState().getValue(BlockStateProperties.FACING);
        BlockPos target = worldPosition.relative(output);
        MjReceiver receiver = world.hasChunkAt(target) && world.getBlockEntity(target) instanceof MjReceiver found ? found : null;
        long offered = Math.min(energy, (redstone() ? 4 : 100) * MJ);
        if (pistonPart == 0 && powered && receiver != null
                && receiver.receivePower(offered, output.getOpposite(), redstone(), true) > 0) pistonPart = 1;
        if (pistonPart != 0) {
            double speed = switch (stage()) { case 0 -> 0.02; case 1 -> 0.04; case 2 -> 0.08; case 3 -> 0.12; default -> 0; };
            piston += redstone() ? speed / 2 : speed;
            if (piston > 0.5 && pistonPart == 1) {
                pistonPart = 2;
                if (receiver != null) energy -= receiver.receivePower(offered, output.getOpposite(), redstone(), false);
            }
            if (piston >= 1) { piston = 0; pistonPart = 0; }
        }
        int stroke = (int) Math.round((piston <= 0.5 ? piston : 1 - piston) * 8);
        BlockState next = getBlockState().setValue(EngineBlock.STAGE, stage()).setValue(EngineBlock.STROKE, stroke);
        if (next != getBlockState()) world.setBlock(worldPosition, next, Block.UPDATE_CLIENTS);
        setChanged();
    }

    private int stage() {
        double fraction = (heat - 20) / 230;
        return fraction < 0.25 ? 0 : fraction < 0.5 ? 1 : fraction < 0.75 ? 2 : fraction < 0.85 ? 3 : 4;
    }

    private void burnFuel(ServerLevel world) {
        ItemStack stack = fuel.getFirst();
        int duration = ResolvableInt.getFromItem(stack, DataComponents.COOKING_FUEL, CookingFuel::burnTime, getLootContext(world), 0);
        if (duration <= 0) return;
        totalBurnTime = burnTime = duration;
        var remainder = stack.getItem().getCraftingRemainder();
        stack.shrink(1);
        if (remainder != null) {
            if (stack.isEmpty()) fuel.set(0, remainder.create());
            else Containers.dropItemStack(world, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, remainder.create());
        }
    }

    @Override
    public long receivePower(long offered, Direction from, boolean redstoneEngine, boolean simulate) {
        if (redstoneEngine || redstone() || offered <= 0 || from == getBlockState().getValue(BlockStateProperties.FACING)) return 0;
        long accepted = Math.min(offered, Math.max(0, capacity() - energy));
        if (!simulate) { energy += accepted; setChanged(); }
        return accepted;
    }

    @Override public int getContainerSize() { return 1; }
    @Override protected NonNullList<ItemStack> getItems() { return fuel; }
    @Override protected void setItems(NonNullList<ItemStack> items) { fuel = items; }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return !redstone() && stack.has(DataComponents.COOKING_FUEL); }
    @Override protected Component getDefaultName() { return Component.translatable(redstone() ? "block.buildcraft.engine_redstone" : "block.buildcraft.engine_stirling"); }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) { return new EngineMenu(id, inventory, this, data); }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) Containers.dropContents(level, worldPosition, this);
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        ContainerHelper.saveAllItems(out, fuel);
        out.putLong("energy", energy);
        out.putLong("integral", integral);
        out.putDouble("heat", heat);
        out.putInt("burn_time", burnTime);
        out.putInt("total_burn_time", totalBurnTime);
        out.putDouble("piston", piston);
        out.putInt("piston_part", pistonPart);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        fuel = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(in, fuel);
        energy = Math.clamp(in.getLongOr("energy", 0), 0, capacity());
        integral = in.getLongOr("integral", 0);
        heat = Math.clamp(in.getDoubleOr("heat", 20), 20, 250);
        burnTime = Math.max(0, in.getIntOr("burn_time", 0));
        totalBurnTime = Math.max(burnTime, in.getIntOr("total_burn_time", 0));
        piston = Math.clamp(in.getDoubleOr("piston", 0), 0, 1);
        pistonPart = Math.clamp(in.getIntOr("piston_part", 0), 0, 2);
    }
}
