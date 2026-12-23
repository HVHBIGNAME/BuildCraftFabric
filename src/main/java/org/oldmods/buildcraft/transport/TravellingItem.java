package org.oldmods.buildcraft.transport;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class TravellingItem {
    public final ItemStack stack;
    public final Direction incoming;
    public Direction outgoing;
    public double progress;
    public final double speed;
    public long lastMoved;

    public TravellingItem(ItemStack stack, Direction incoming, double speed, long time) {
        this.stack = stack;
        this.incoming = incoming;
        this.speed = speed;
        this.lastMoved = time;
    }

    public TravellingItem copy() {
        TravellingItem copy = new TravellingItem(stack.copy(), incoming, speed, lastMoved);
        copy.progress = progress;
        copy.outgoing = outgoing;
        return copy;
    }

    public void save(ValueOutput out) {
        out.store("stack", ItemStack.CODEC, stack);
        out.store("incoming", Direction.CODEC, incoming);
        if (outgoing != null) out.store("outgoing", Direction.CODEC, outgoing);
        out.putDouble("progress", progress);
        out.putDouble("speed", speed);
        out.putLong("last_moved", lastMoved);
    }

    public static TravellingItem load(ValueInput in) {
        TravellingItem item = new TravellingItem(in.read("stack", ItemStack.CODEC).orElse(ItemStack.EMPTY),
                in.read("incoming", Direction.CODEC).orElse(Direction.UP),
                Math.clamp(in.getDoubleOr("speed", 0.08), 0.01, 0.25), in.getLongOr("last_moved", 0));
        item.outgoing = in.read("outgoing", Direction.CODEC).orElse(null);
        item.progress = Math.clamp(in.getDoubleOr("progress", 0), 0, 1);
        return item;
    }
}
