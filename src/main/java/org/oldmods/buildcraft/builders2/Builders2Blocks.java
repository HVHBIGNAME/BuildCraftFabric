package org.oldmods.buildcraft.builders2;

import java.util.List;
import java.util.function.Function;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;

import org.oldmods.buildcraft.core.BuildCraft;

/** Isolated registration surface for the Builders2 port. */
public final class Builders2Blocks {
    public static final FillerBlock FILLER = register("filler", FillerBlock::new,
            BlockBehaviour.Properties.of().strength(5F).sound(SoundType.METAL));
    public static final BuilderBlock BUILDER = register("builder", BuilderBlock::new,
            BlockBehaviour.Properties.of().strength(5F).sound(SoundType.METAL));

    private Builders2Blocks() { }

    public static List<Block> all() { return List.of(FILLER, BUILDER); }

    private static <T extends Block> T register(String name, Function<BlockBehaviour.Properties, T> factory,
                                                BlockBehaviour.Properties properties) {
        var id = BuildCraft.id(name);
        T block = Registry.register(BuiltInRegistries.BLOCK, id,
                factory.apply(properties.setId(ResourceKey.create(Registries.BLOCK, id))));
        Registry.register(BuiltInRegistries.ITEM, id,
                new BlockItem(block, new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id))));
        return block;
    }
}
