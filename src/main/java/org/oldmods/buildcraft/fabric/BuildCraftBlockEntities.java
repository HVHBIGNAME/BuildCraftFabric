package org.oldmods.buildcraft.fabric;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

import org.oldmods.buildcraft.core.BuildCraft;
import org.oldmods.buildcraft.core.BuildCraftBlocks;
import org.oldmods.buildcraft.transport.PipeBlockEntity;
import org.oldmods.buildcraft.transport.PipeKind;
import org.oldmods.buildcraft.energy.EngineBlockEntity;
import org.oldmods.buildcraft.builders.QuarryBlockEntity;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import org.oldmods.buildcraft.fluid.FluidPipeBlockEntity;
import org.oldmods.buildcraft.fluid.TankBlockEntity;
import org.oldmods.buildcraft.fluid.PumpBlockEntity;
import org.oldmods.buildcraft.power.PowerPipeBlockEntity;
import org.oldmods.buildcraft.combustion.CombustionBlockEntity;
import org.oldmods.buildcraft.refining.RefineryBlockEntity;
import org.oldmods.buildcraft.silicon.AssemblyTableBlockEntity;
import org.oldmods.buildcraft.silicon.LaserBlockEntity;
import org.oldmods.buildcraft.robotics.ZonePlannerBlockEntity;

public final class BuildCraftBlockEntities {
    public static final BlockEntityType<TankBlockEntity> TANK = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            BuildCraft.id("tank"), FabricBlockEntityTypeBuilder.create(TankBlockEntity::new, BuildCraftBlocks.TANK).build());
    public static final BlockEntityType<PumpBlockEntity> PUMP = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            BuildCraft.id("pump"), FabricBlockEntityTypeBuilder.create(PumpBlockEntity::new, BuildCraftBlocks.PUMP).build());
    public static final BlockEntityType<FluidPipeBlockEntity> FLUID_PIPE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            BuildCraft.id("fluid_pipe"), FabricBlockEntityTypeBuilder.create(FluidPipeBlockEntity::new,
                    BuildCraftBlocks.FLUID_PIPES.values().toArray(Block[]::new)).build());
    public static final BlockEntityType<PowerPipeBlockEntity> POWER_PIPE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            BuildCraft.id("power_pipe"), FabricBlockEntityTypeBuilder.create(PowerPipeBlockEntity::new,
                    BuildCraftBlocks.POWER_PIPES.values().toArray(Block[]::new)).build());
    public static final BlockEntityType<CombustionBlockEntity> COMBUSTION_ENGINE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            BuildCraft.id("engine_combustion"), FabricBlockEntityTypeBuilder.create(CombustionBlockEntity::new, BuildCraftBlocks.COMBUSTION_ENGINE).build());
    public static final BlockEntityType<RefineryBlockEntity> REFINERY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            BuildCraft.id("refinery"), FabricBlockEntityTypeBuilder.create(RefineryBlockEntity::new, BuildCraftBlocks.REFINERY).build());
    public static final BlockEntityType<AssemblyTableBlockEntity> ASSEMBLY_TABLE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            BuildCraft.id("assembly_table"), FabricBlockEntityTypeBuilder.create(AssemblyTableBlockEntity::new, BuildCraftBlocks.ASSEMBLY_TABLE).build());
    public static final BlockEntityType<LaserBlockEntity> LASER = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            BuildCraft.id("laser"), FabricBlockEntityTypeBuilder.create(LaserBlockEntity::new, BuildCraftBlocks.LASER).build());
    public static final BlockEntityType<ZonePlannerBlockEntity> ZONE_PLANNER = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            BuildCraft.id("zone_planner"), FabricBlockEntityTypeBuilder.create(ZonePlannerBlockEntity::new,
                    BuildCraftBlocks.ZONE_PLANNER).build());
    public static final BlockEntityType<PipeBlockEntity> PIPE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            BuildCraft.id("pipe"), FabricBlockEntityTypeBuilder.create(PipeBlockEntity::new,
                    BuildCraftBlocks.ITEM_PIPES.values().toArray(Block[]::new)).build());
    public static final BlockEntityType<EngineBlockEntity> ENGINE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            BuildCraft.id("engine"), FabricBlockEntityTypeBuilder.create(EngineBlockEntity::new,
                    BuildCraftBlocks.REDSTONE_ENGINE, BuildCraftBlocks.STIRLING_ENGINE).build());
    public static final BlockEntityType<QuarryBlockEntity> QUARRY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            BuildCraft.id("quarry"), FabricBlockEntityTypeBuilder.create(QuarryBlockEntity::new, BuildCraftBlocks.QUARRY).build());

    private BuildCraftBlockEntities() { }

    public static void initialize() {
        FluidStorage.SIDED.registerForBlockEntity(TankBlockEntity::storage, TANK);
        FluidStorage.SIDED.registerForBlockEntity(PumpBlockEntity::storage, PUMP);
        FluidStorage.SIDED.registerForBlockEntity((pipe, side) -> pipe.kind() == PipeKind.SANDSTONE
                ? null : pipe.storage(side), FLUID_PIPE);
        FluidStorage.SIDED.registerForBlockEntity(CombustionBlockEntity::storage, COMBUSTION_ENGINE);
        FluidStorage.SIDED.registerForBlockEntity(RefineryBlockEntity::storage, REFINERY);
        ItemStorage.SIDED.registerForBlockEntity((pipe, side) -> pipe.kind() == PipeKind.SANDSTONE
                ? null : pipe.storage(side == null ? Direction.UP : side), PIPE);
        ItemStorage.SIDED.registerForBlockEntity((engine, side) -> engine.redstone() ? Storage.empty() : ContainerStorage.of(engine, side), ENGINE);
        BuildCraftMenus.register();
        ItemStorage.SIDED.registerForBlockEntity((quarry, side) -> ContainerStorage.of(quarry, side), QUARRY);
        ItemStorage.SIDED.registerForBlockEntity((table, side) -> ContainerStorage.of(table, side), ASSEMBLY_TABLE);
    }
}
