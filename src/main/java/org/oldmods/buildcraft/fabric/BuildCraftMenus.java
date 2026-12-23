package org.oldmods.buildcraft.fabric;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import org.oldmods.buildcraft.core.BuildCraft;
import org.oldmods.buildcraft.energy.EngineMenu;

public final class BuildCraftMenus {
    public static final MenuType<EngineMenu> ENGINE = new MenuType<>(EngineMenu::new, FeatureFlags.DEFAULT_FLAGS);

    private BuildCraftMenus() { }

    public static void register() { Registry.register(BuiltInRegistries.MENU, BuildCraft.id("engine"), ENGINE); }
}
