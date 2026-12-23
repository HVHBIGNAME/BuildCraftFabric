/* Copyright (c) 2017 SpaceToad and the BuildCraft team
 * Copyright (c) 2026 OldModsPort contributors
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * See LICENSES/MPL-2.0.txt or https://mozilla.org/MPL/2.0/.
 */
package org.oldmods.buildcraft.transport;

public enum PipeKind {
    WOOD, COBBLESTONE, STONE, GOLD, IRON, SANDSTONE, VOID;

    public boolean connectsTo(PipeKind other) {
        if (this == WOOD && other == WOOD) return false;
        return !(this == COBBLESTONE && other == STONE || this == STONE && other == COBBLESTONE);
    }

    public double adjustSpeed(double speed) {
        return switch (this) {
            case GOLD -> Math.min(0.25, speed + 0.07);
            case STONE -> Math.max(0.01, speed - 0.008);
            case COBBLESTONE -> Math.max(0.01, speed - 0.02);
            default -> speed;
        };
    }
}
