package org.oldmods.buildcraft.builders;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.oldmods.buildcraft.core.BuildCraftBlocks;
import org.oldmods.buildcraft.energy.MjReceiver;
import org.oldmods.buildcraft.fabric.BuildCraftBlockEntities;

public final class QuarryBlockEntity extends BaseContainerBlockEntity implements MjReceiver {
    public static final long CAPACITY = 24_000 * MJ;
    private NonNullList<ItemStack> output = NonNullList.withSize(27, ItemStack.EMPTY);
    private QuarryArea area;
    private long cursor;
    private long energy;
    private boolean finished;
    private final List<BlockPos> frame = new ArrayList<>();
    private int frameIndex;

    public QuarryBlockEntity(BlockPos pos, BlockState state) { super(BuildCraftBlockEntities.QUARRY, pos, state); }
    public QuarryArea area() { return area; }
    public long cursor() { return cursor; }
    public long energy() { return energy; }
    public boolean finished() { return finished; }

    public Component status() {
        return Component.translatable("message.buildcraft.quarry_status", energy / MJ,
                area == null ? 0 : area.position(cursor).getY(), finished ? "✓" : "…");
    }

    public static void tick(Level level, BlockPos pos, BlockState state, QuarryBlockEntity quarry) {
        quarry.serverTick((ServerLevel) level);
    }

    private void serverTick(ServerLevel world) {
        if (area == null) {
            area = QuarryArea.discover(world, worldPosition, getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite());
            createFramePlan();
            sync();
        }
        if (world.getGameTime() % 4 == 0) exportItems();
        if (finished || energy <= 0) return;
        if (frameIndex < frame.size()) { buildFrame(world); return; }
        for (int skipped = 0; skipped < 32; skipped++) {
            BlockPos target = area.position(cursor);
            if (target.getY() < world.getMinY()) { finished = true; sync(); return; }
            if (!world.hasChunkAt(target) || !world.getWorldBorder().isWithinBounds(target)) return;
            BlockState state = world.getBlockState(target);
            float hardness = state.getDestroySpeed(world, target);
            if (state.isAir() || !state.getFluidState().isEmpty() || hardness < 0) { cursor++; setChanged(); continue; }
            long cost = (long) Math.floor(32 * MJ * (hardness + 1));
            if (energy < cost) return;
            List<ItemStack> drops = Block.getDrops(state, world, target, world.getBlockEntity(target), null, new ItemStack(Items.DIAMOND_PICKAXE));
            Container contents = world.getBlockEntity(target) instanceof Container container
                    && !(world.getBlockEntity(target) instanceof ShulkerBoxBlockEntity) ? container : null;
            List<ItemStack> savedContents = new ArrayList<>();
            if (contents != null) {
                drops = new ArrayList<>(drops);
                for (int slot = 0; slot < contents.getContainerSize(); slot++) {
                    ItemStack stack = contents.getItem(slot).copy();
                    savedContents.add(stack);
                    if (!stack.isEmpty()) drops.add(stack);
                }
            }
            NonNullList<ItemStack> after = planInsertion(drops);
            if (after == null) return;
            boolean removed = false;
            try {
                if (contents != null) contents.clearContent();
                removed = world.setBlock(target, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            } finally {
                if (!removed && contents != null) {
                    for (int slot = 0; slot < savedContents.size(); slot++) contents.setItem(slot, savedContents.get(slot));
                }
            }
            if (!removed) return;
            output = after;
            energy -= cost;
            cursor++;
            world.levelEvent(2001, target, Block.getId(state));
            sync();
            return;
        }
        sync();
    }

    private NonNullList<ItemStack> planInsertion(List<ItemStack> drops) {
        NonNullList<ItemStack> planned = NonNullList.withSize(27, ItemStack.EMPTY);
        for (int i = 0; i < 27; i++) planned.set(i, output.get(i).copy());
        for (ItemStack drop : drops) {
            ItemStack remaining = drop.copy();
            for (int pass = 0; pass < 2 && !remaining.isEmpty(); pass++) {
                for (int slot = 0; slot < 27 && !remaining.isEmpty(); slot++) {
                    ItemStack existing = planned.get(slot);
                    if (pass == 0 && ItemStack.isSameItemSameComponents(existing, remaining)) {
                        int count = Math.min(remaining.getCount(), existing.getMaxStackSize() - existing.getCount());
                        existing.grow(count); remaining.shrink(count);
                    } else if (pass == 1 && existing.isEmpty()) {
                        planned.set(slot, remaining.split(Math.min(remaining.getMaxStackSize(), remaining.getCount())));
                    }
                }
            }
            if (!remaining.isEmpty()) return null;
        }
        return planned;
    }

    private void exportItems() {
        if (isEmpty()) return;
        for (Direction side : Direction.values()) {
            BlockPos target = worldPosition.relative(side);
            if (!level.hasChunkAt(target)) continue;
            StorageUtil.move(ContainerStorage.of(this, null), ItemStorage.SIDED.find(level, target, side.getOpposite()),
                    variant -> true, 64, null);
        }
    }

    private void createFramePlan() {
        frame.clear();
        int y = area.topY() + 4;
        for (int x = area.minX() - 1; x <= area.maxX() + 1; x++) {
            frame.add(new BlockPos(x, y, area.minZ() - 1));
            frame.add(new BlockPos(x, y, area.maxZ() + 1));
        }
        for (int z = area.minZ(); z <= area.maxZ(); z++) {
            frame.add(new BlockPos(area.minX() - 1, y, z));
            frame.add(new BlockPos(area.maxX() + 1, y, z));
        }
        for (int x : new int[]{area.minX() - 1, area.maxX() + 1}) {
            for (int z : new int[]{area.minZ() - 1, area.maxZ() + 1}) {
                for (int dy = 1; dy <= 3; dy++) frame.add(new BlockPos(x, area.topY() + dy, z));
            }
        }
    }

    private void buildFrame(ServerLevel world) {
        BlockPos pos = frame.get(frameIndex);
        if (!world.hasChunkAt(pos) || energy < 24 * MJ) return;
        BlockState state = world.getBlockState(pos);
        if (state.isAir() && world.setBlock(pos, BuildCraftBlocks.FRAME.defaultBlockState(), Block.UPDATE_ALL)) energy -= 24 * MJ;
        frameIndex++;
        sync();
    }

    @Override
    public long receivePower(long offered, Direction from, boolean redstoneEngine, boolean simulate) {
        if (redstoneEngine || offered <= 0 || finished) return 0;
        long accepted = Math.min(offered, CAPACITY - energy);
        if (!simulate) { energy += accepted; setChanged(); }
        return accepted;
    }

    @Override public int getContainerSize() { return 27; }
    @Override protected NonNullList<ItemStack> getItems() { return output; }
    @Override protected void setItems(NonNullList<ItemStack> items) { output = items; }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return false; }
    @Override protected Component getDefaultName() { return Component.translatable("block.buildcraft.quarry"); }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) { return ChestMenu.threeRows(id, inventory, this); }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) Containers.dropContents(level, worldPosition, this);
        super.preRemoveSideEffects(pos, state);
    }

    private void sync() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        ContainerHelper.saveAllItems(out, output);
        out.putLong("energy", energy);
        out.putLong("cursor", cursor);
        out.putBoolean("finished", finished);
        out.putInt("frame_index", frameIndex);
        if (area != null) out.putIntArray("area", new int[]{area.minX(), area.minZ(), area.maxX(), area.maxZ(), area.topY()});
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        output = NonNullList.withSize(27, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(in, output);
        energy = Math.clamp(in.getLongOr("energy", 0), 0, CAPACITY);
        cursor = Math.max(0, in.getLongOr("cursor", 0));
        finished = in.getBooleanOr("finished", false);
        int[] bounds = in.getIntArray("area").orElse(new int[0]);
        if (bounds.length == 5) {
            area = new QuarryArea(bounds[0], bounds[1], bounds[2], bounds[3], bounds[4]);
            createFramePlan();
        } else area = null;
        frameIndex = Math.clamp(in.getIntOr("frame_index", 0), 0, frame.size());
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveWithoutMetadata(lookup); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
