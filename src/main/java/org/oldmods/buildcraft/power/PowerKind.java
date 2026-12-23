package org.oldmods.buildcraft.power;

public enum PowerKind {
    WOOD(2, 1), COBBLESTONE(8, 2), STONE(16, 4), GOLD(64, 16), IRON(32, 8), DIAMOND(8, 2);

    private final long capacityMj;
    private final long limitMj;

    PowerKind(long capacityMj, long limitMj) {
        this.capacityMj = capacityMj;
        this.limitMj = limitMj;
    }

    public long capacity() { return capacityMj * 1_000_000L; }
    public long transferLimit() { return limitMj * 1_000_000L; }

    public boolean connectsTo(PowerKind other) {
        return !(this == COBBLESTONE && other == STONE || this == STONE && other == COBBLESTONE);
    }
}
