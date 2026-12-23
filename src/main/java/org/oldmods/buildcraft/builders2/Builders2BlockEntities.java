package org.oldmods.buildcraft.builders2;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

import org.oldmods.buildcraft.core.BuildCraft;

/** Isolated block-entity and sided inventory registration for Builders2. */
public final class Builders2BlockEntities {
    public static final BlockEntityType<FillerBlockEntity> FILLER = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, BuildCraft.id("filler"),
            FabricBlockEntityTypeBuilder.create(FillerBlockEntity::new, Builders2Blocks.FILLER).build());
    public static final BlockEntityType<BuilderBlockEntity> BUILDER = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, BuildCraft.id("builder"),
            FabricBlockEntityTypeBuilder.create(BuilderBlockEntity::new, Builders2Blocks.BUILDER).build());

    private Builders2BlockEntities() { }

    public static void initialize() {
        ItemStorage.SIDED.registerForBlockEntity((entity, side) -> ContainerStorage.of(entity, side), FILLER);
        ItemStorage.SIDED.registerForBlockEntity((entity, side) -> ContainerStorage.of(entity, side), BUILDER);
    }
}
