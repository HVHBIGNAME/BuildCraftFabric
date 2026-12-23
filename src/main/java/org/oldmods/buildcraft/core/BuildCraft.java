package org.oldmods.buildcraft.core;

import net.minecraft.resources.Identifier;

public final class BuildCraft {
    public static final String MOD_ID = "buildcraft";

    private BuildCraft() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
