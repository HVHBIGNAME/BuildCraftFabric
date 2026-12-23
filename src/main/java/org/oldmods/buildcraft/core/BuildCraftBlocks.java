package org.oldmods.buildcraft.core;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import org.oldmods.buildcraft.transport.PipeBlock;
import org.oldmods.buildcraft.transport.PipeKind;
import org.oldmods.buildcraft.energy.EngineBlock;
import org.oldmods.buildcraft.builders.QuarryBlock;
import org.oldmods.buildcraft.builders.LandmarkBlock;
import org.oldmods.buildcraft.builders.FrameBlock;
import org.oldmods.buildcraft.fluid.FluidPipeBlock;
import org.oldmods.buildcraft.fluid.TankBlock;
import org.oldmods.buildcraft.fluid.PumpBlock;
import org.oldmods.buildcraft.power.PowerKind;
import org.oldmods.buildcraft.power.PowerPipeBlock;
import org.oldmods.buildcraft.combustion.CombustionBlock;
import org.oldmods.buildcraft.refining.RefineryBlock;
import org.oldmods.buildcraft.silicon.AssemblyTableBlock;
import org.oldmods.buildcraft.silicon.LaserBlock;
import org.oldmods.buildcraft.robotics.ZonePlannerBlock;

public final class BuildCraftBlocks {
    public static final Map<PipeKind, PipeBlock> ITEM_PIPES = new EnumMap<>(PipeKind.class);
    public static final Map<PipeKind, FluidPipeBlock> FLUID_PIPES = new EnumMap<>(PipeKind.class);
    public static final Map<PowerKind, PowerPipeBlock> POWER_PIPES = new EnumMap<>(PowerKind.class);
    public static final TankBlock TANK = register("tank", TankBlock::new,
            BlockBehaviour.Properties.of().strength(0.5F).noOcclusion().sound(SoundType.GLASS));
    public static final PumpBlock PUMP = register("pump", PumpBlock::new,
            BlockBehaviour.Properties.of().strength(5F).sound(SoundType.METAL));
    public static final CombustionBlock COMBUSTION_ENGINE = register("engine_combustion", CombustionBlock::new,
            BlockBehaviour.Properties.of().strength(2.5F).noOcclusion().sound(SoundType.METAL));
    public static final RefineryBlock REFINERY = register("refinery", RefineryBlock::new,
            BlockBehaviour.Properties.of().strength(3F).sound(SoundType.METAL));
    public static final AssemblyTableBlock ASSEMBLY_TABLE = register("assembly_table", AssemblyTableBlock::new,
            BlockBehaviour.Properties.of().strength(3F).sound(SoundType.METAL));
    public static final LaserBlock LASER = register("laser", LaserBlock::new,
            BlockBehaviour.Properties.of().strength(3F).sound(SoundType.METAL));
    public static final ZonePlannerBlock ZONE_PLANNER = register("zone_planner", ZonePlannerBlock::new,
            BlockBehaviour.Properties.of().strength(2F).sound(SoundType.METAL));
    public static final EngineBlock REDSTONE_ENGINE = register("engine_redstone", p -> new EngineBlock(true, p),
            BlockBehaviour.Properties.of().strength(2.5F).noOcclusion().sound(SoundType.WOOD));
    public static final EngineBlock STIRLING_ENGINE = register("engine_stirling", p -> new EngineBlock(false, p),
            BlockBehaviour.Properties.of().strength(2.5F).noOcclusion().sound(SoundType.STONE));
    public static final QuarryBlock QUARRY = register("quarry", QuarryBlock::new,
            BlockBehaviour.Properties.of().strength(5F).sound(SoundType.METAL));
    public static final FrameBlock FRAME = register("frame", FrameBlock::new,
            BlockBehaviour.Properties.of().strength(1F).noOcclusion().sound(SoundType.METAL));
    public static final LandmarkBlock LANDMARK = register("landmark", LandmarkBlock::new,
            BlockBehaviour.Properties.of().strength(0.2F).noOcclusion().lightLevel(state -> 7));

    static {
        for (PipeKind kind : PipeKind.values()) {
            ITEM_PIPES.put(kind, register("pipe_" + kind.name().toLowerCase(Locale.ROOT) + "_item",
                    properties -> new PipeBlock(kind, properties),
                    BlockBehaviour.Properties.of().strength(0.25F).noOcclusion().sound(SoundType.GLASS)));
            FLUID_PIPES.put(kind, register("pipe_" + kind.name().toLowerCase(Locale.ROOT) + "_fluid",
                    properties -> new FluidPipeBlock(kind, properties),
                    BlockBehaviour.Properties.of().strength(0.25F).noOcclusion().sound(SoundType.GLASS)));
        }
        for (PowerKind kind : PowerKind.values()) {
            POWER_PIPES.put(kind, register("pipe_" + kind.name().toLowerCase(Locale.ROOT) + "_power",
                    properties -> new PowerPipeBlock(kind, properties),
                    BlockBehaviour.Properties.of().strength(0.25F).noOcclusion().sound(SoundType.GLASS)));
        }
    }

    private BuildCraftBlocks() { }

    public static List<Block> all() {
        var result = new java.util.ArrayList<Block>(ITEM_PIPES.values());
        result.addAll(FLUID_PIPES.values());
        result.addAll(POWER_PIPES.values());
        result.add(TANK);
        result.add(PUMP);
        result.add(COMBUSTION_ENGINE);
        result.add(REFINERY);
        result.add(ASSEMBLY_TABLE);
        result.add(LASER);
        result.add(ZONE_PLANNER);
        result.add(REDSTONE_ENGINE);
        result.add(STIRLING_ENGINE);
        result.add(QUARRY);
        result.add(LANDMARK);
        result.add(FRAME);
        return List.copyOf(result);
    }

    private static <T extends Block> T register(String name, Function<BlockBehaviour.Properties, T> factory,
                                               BlockBehaviour.Properties properties) {
        var id = BuildCraft.id(name);
        T block = Registry.register(BuiltInRegistries.BLOCK, id, factory.apply(properties.setId(ResourceKey.create(Registries.BLOCK, id))));
        Registry.register(BuiltInRegistries.ITEM, id, new BlockItem(block, new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id))));
        return block;
    }
}
