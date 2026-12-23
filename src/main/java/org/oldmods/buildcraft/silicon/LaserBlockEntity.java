package org.oldmods.buildcraft.silicon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.oldmods.buildcraft.energy.MjReceiver;
import org.oldmods.buildcraft.fabric.BuildCraftBlockEntities;

/** Stores MJ and feeds one adjacent assembly table per tick. */
public final class LaserBlockEntity extends BlockEntity implements MjReceiver {
    public static final long CAPACITY = 10_000 * MJ;
    private long energy;

    public LaserBlockEntity(BlockPos pos, BlockState state) { super(BuildCraftBlockEntities.LASER, pos, state); }

    public static void tick(Level level, BlockPos pos, BlockState state, LaserBlockEntity laser) {
        for (Direction side : Direction.values()) {
            BlockEntity found = level.getBlockEntity(pos.relative(side));
            if (found instanceof AssemblyTableBlockEntity table && laser.energy >= AssemblyTableBlockEntity.JOB_COST) {
                long sent = table.receivePower(AssemblyTableBlockEntity.JOB_COST, side.getOpposite(), false, false);
                laser.energy -= sent;
                if (sent > 0) laser.setChanged();
                break;
            }
        }
    }

    public long energy() { return energy; }

    @Override public long receivePower(long offered, Direction from, boolean redstoneEngine, boolean simulate) {
        if (redstoneEngine || offered <= 0) return 0;
        long accepted = Math.min(offered, CAPACITY - energy);
        if (!simulate && accepted > 0) { energy += accepted; setChanged(); }
        return accepted;
    }

    @Override protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput out) {
        super.saveAdditional(out);
        out.putLong("energy", energy);
    }

    @Override protected void loadAdditional(net.minecraft.world.level.storage.ValueInput in) {
        super.loadAdditional(in);
        energy = Math.clamp(in.getLongOr("energy", 0), 0, CAPACITY);
    }
}
