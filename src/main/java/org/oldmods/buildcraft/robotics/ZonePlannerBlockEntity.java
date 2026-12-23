package org.oldmods.buildcraft.robotics;

import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.oldmods.buildcraft.fabric.BuildCraftBlockEntities;

/** Stores only zone geometry; robotics machines can query {@link #workingZone()}. */
public final class ZonePlannerBlockEntity extends BlockEntity {
    private BlockPos cornerA;
    private BlockPos cornerB;
    private int radius;

    public ZonePlannerBlockEntity(BlockPos pos, BlockState state) {
        super(BuildCraftBlockEntities.ZONE_PLANNER, pos, state);
    }

    public Optional<BlockPos> cornerA() { return Optional.ofNullable(cornerA); }
    public Optional<BlockPos> cornerB() { return Optional.ofNullable(cornerB); }
    public int radius() { return radius; }

    public boolean isConfigured() {
        return workingZone().isPresent();
    }

    /** Two corners take precedence. A radius uses corner A as its center. */
    public Optional<WorkingZone> workingZone() {
        if (cornerA != null && cornerB != null) return Optional.of(WorkingZone.between(cornerA, cornerB));
        if (cornerA != null && radius > 0) return Optional.of(WorkingZone.radius(cornerA, radius));
        return Optional.empty();
    }

    public void setCornerA(BlockPos pos) {
        cornerA = pos.immutable();
        changed();
    }

    public void setCornerB(BlockPos pos) {
        cornerB = pos.immutable();
        changed();
    }

    public void setRadius(int value) {
        radius = Math.clamp(value, 0, 128);
        changed();
    }

    public void clearZone() {
        cornerA = cornerB = null;
        radius = 0;
        changed();
    }

    /** Comparator reports configured state, with the zone volume scaled to 1..15. */
    public int comparatorOutput() {
        Optional<WorkingZone> zone = workingZone();
        if (zone.isEmpty()) return 0;
        long volume = zone.get().volume();
        return (int) Math.clamp((volume + 4095) / 4096, 1L, 15L);
    }

    public Component describe() {
        return Component.literal(workingZone().map(zone -> "Zone " + zone.min() + " to " + zone.max())
                .orElse("Zone planner: select a corner or set a radius"));
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        savePos(out, "corner_a", cornerA);
        savePos(out, "corner_b", cornerB);
        out.putInt("radius", radius);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        cornerA = loadPos(in, "corner_a");
        cornerB = loadPos(in, "corner_b");
        radius = Math.clamp(in.getIntOr("radius", 0), 0, 128);
    }

    private static void savePos(ValueOutput out, String key, BlockPos pos) {
        if (pos != null) out.putIntArray(key, new int[]{pos.getX(), pos.getY(), pos.getZ()});
    }

    private static BlockPos loadPos(ValueInput in, String key) {
        int[] value = in.getIntArray(key).orElse(new int[0]);
        return value.length == 3 ? new BlockPos(value[0], value[1], value[2]) : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveWithoutMetadata(lookup); }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    public record WorkingZone(BlockPos min, BlockPos max) {
        public WorkingZone {
            min = min.immutable();
            max = max.immutable();
        }

        static WorkingZone between(BlockPos first, BlockPos second) {
            return new WorkingZone(new BlockPos(Math.min(first.getX(), second.getX()), Math.min(first.getY(), second.getY()), Math.min(first.getZ(), second.getZ())),
                    new BlockPos(Math.max(first.getX(), second.getX()), Math.max(first.getY(), second.getY()), Math.max(first.getZ(), second.getZ())));
        }

        static WorkingZone radius(BlockPos center, int radius) {
            return new WorkingZone(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius));
        }

        public long volume() {
            return (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        }

        public boolean contains(BlockPos pos) {
            return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                    && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                    && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
        }
    }
}
