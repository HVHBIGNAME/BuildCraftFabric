package org.oldmods.buildcraft.energy;

import net.minecraft.core.Direction;

public interface MjReceiver {
    long MJ = 1_000_000L;

    /** Returns accepted microjoules. Redstone engines can power extraction pipes and pumps. */
    long receivePower(long offered, Direction from, boolean redstoneEngine, boolean simulate);
}
