package org.oldmods.buildcraft.core;

import java.util.List;
import java.util.function.Function;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

import org.oldmods.buildcraft.core.item.WrenchItem;
import org.oldmods.buildcraft.oil.BuildCraftFluids;

public final class BuildCraftItems {
    public static final Item GEAR_WOOD = register("gear_wood", Item::new, new Item.Properties());
    public static final Item GEAR_STONE = register("gear_stone", Item::new, new Item.Properties());
    public static final Item GEAR_IRON = register("gear_iron", Item::new, new Item.Properties());
    public static final Item GEAR_GOLD = register("gear_gold", Item::new, new Item.Properties());
    public static final Item GEAR_DIAMOND = register("gear_diamond", Item::new, new Item.Properties());
    public static final Item WRENCH = register("wrench", WrenchItem::new, new Item.Properties().stacksTo(1));
    public static final Item PIPE_SEALANT = register("pipe_sealant", Item::new, new Item.Properties());

    private BuildCraftItems() {
    }

    public static List<Item> all() {
        return List.of(GEAR_WOOD, GEAR_STONE, GEAR_IRON, GEAR_GOLD, GEAR_DIAMOND, WRENCH, PIPE_SEALANT,
                BuildCraftFluids.OIL_BUCKET, BuildCraftFluids.FUEL_BUCKET);
    }

    private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BuildCraft.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
    }
}
