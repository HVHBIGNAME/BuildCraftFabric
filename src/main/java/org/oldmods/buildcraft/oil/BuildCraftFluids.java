package org.oldmods.buildcraft.oil;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.oldmods.buildcraft.core.BuildCraft;

/** Registration owner for the two real, placeable BuildCraft fluids. */
public final class BuildCraftFluids {
    public static final FlowingFluid OIL = registerFluid("oil", new OilFluid());
    public static final FlowingFluid OIL_FLOWING = registerFluid("flowing_oil", new OilFluid.Flowing(OIL));
    public static final FlowingFluid FUEL = registerFluid("fuel", new FuelFluid());
    public static final FlowingFluid FUEL_FLOWING = registerFluid("flowing_fuel", new FuelFluid.Flowing(FUEL));

    public static final Block OIL_BLOCK = registerBlock("oil", OIL, 0.12F);
    public static final Block FUEL_BLOCK = registerBlock("fuel", FUEL, 0.16F);
    public static final Item OIL_BUCKET = registerBucket("oil_bucket", OIL);
    public static final Item FUEL_BUCKET = registerBucket("fuel_bucket", FUEL);

    private BuildCraftFluids() { }

    public static void initialize() {
        // Touching this class is enough to force deterministic static registration.
        FluidVariantAttributes.register(OIL, new Attributes("Oil", 0xFF17120D, 500, 900));
        FluidVariantAttributes.register(OIL_FLOWING, new Attributes("Oil", 0xFF17120D, 500, 900));
        FluidVariantAttributes.register(FUEL, new Attributes("Fuel", 0xFFB83B12, 800, 700));
        FluidVariantAttributes.register(FUEL_FLOWING, new Attributes("Fuel", 0xFFB83B12, 800, 700));
    }

    private static <T extends FlowingFluid> T registerFluid(String name, T fluid) {
        return Registry.register(BuiltInRegistries.FLUID, BuildCraft.id(name), fluid);
    }

    private static Block registerBlock(String name, FlowingFluid fluid, float resistance) {
        var id = BuildCraft.id(name);
        return Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, id),
                new OilLiquidBlock(fluid, BlockBehaviour.Properties.of().liquid().noCollision()
                        .replaceable().strength(100.0F).explosionResistance(resistance)
                        .setId(ResourceKey.create(Registries.BLOCK, id))));
    }

    private static Item registerBucket(String name, FlowingFluid fluid) {
        var id = BuildCraft.id(name);
        return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, id),
                new BucketItem(fluid, new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)
                        .setId(ResourceKey.create(Registries.ITEM, id))));
    }

    private static final class OilLiquidBlock extends LiquidBlock {
        private OilLiquidBlock(FlowingFluid fluid, Properties properties) { super(fluid, properties); }
    }

    private abstract static class BaseFluid extends FlowingFluid {
        private final FlowingFluid source;
        private BaseFluid() { this(null); }
        private BaseFluid(FlowingFluid source) {
            this.source = source;
            registerDefaultState(getStateDefinition().any()
                    .setValue(FALLING, false).setValue(LEVEL, 8));
        }
        @Override protected void createFluidStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Fluid, FluidState> builder) {
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }
        @Override public Fluid getFlowing() { return source == null ? (this instanceof OilFluid ? OIL_FLOWING : FUEL_FLOWING) : this; }
        @Override public Fluid getSource() { return source == null ? this : source; }
        @Override protected boolean canConvertToSource(net.minecraft.server.level.ServerLevel level) { return false; }
        @Override protected void beforeDestroyingBlock(net.minecraft.world.level.LevelAccessor level, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) { }
        @Override protected int getSlopeFindDistance(net.minecraft.world.level.LevelReader level) { return 4; }
        @Override protected int getDropOff(net.minecraft.world.level.LevelReader level) { return 2; }
        @Override public int getTickDelay(net.minecraft.world.level.LevelReader level) { return 8; }
        @Override protected float getExplosionResistance() { return 100.0F; }
        @Override public net.minecraft.world.phys.Vec3 getFlow(net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, FluidState state) { return net.minecraft.world.phys.Vec3.ZERO; }
        @Override protected net.minecraft.world.level.block.state.BlockState createLegacyBlock(FluidState state) {
            Block block = this instanceof OilFluid || source instanceof OilFluid ? OIL_BLOCK : FUEL_BLOCK;
            return block.defaultBlockState().setValue(LiquidBlock.LEVEL, state.isSource() ? 0 : state.getAmount());
        }
        @Override public Item getBucket() { return source == null ? (this instanceof OilFluid ? OIL_BUCKET : FUEL_BUCKET) : getSource().getBucket(); }
        @Override public boolean isSource(FluidState state) { return source == null; }
        @Override public int getAmount(FluidState state) { return source == null ? 8 : state.getValue(LEVEL); }
        @Override protected boolean canBeReplacedWith(FluidState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, Fluid fluid, net.minecraft.core.Direction direction) { return false; }
        @Override protected boolean isRandomlyTicking() { return false; }
        @Override protected int getSpreadDelay(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, FluidState state, FluidState newState) { return 8; }
        @Override public float getHeight(FluidState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos) { return state.isSource() ? 1.0F : state.getAmount() / 9.0F; }
        @Override public float getOwnHeight(FluidState state) { return state.isSource() ? 1.0F : state.getAmount() / 9.0F; }
    }

    private static final class OilFluid extends BaseFluid {
        private static final class Flowing extends BaseFluid { private Flowing(FlowingFluid source) { super(source); } }
    }
    private static final class FuelFluid extends BaseFluid {
        private static final class Flowing extends BaseFluid { private Flowing(FlowingFluid source) { super(source); } }
    }

    private record Attributes(String name, int color, int temperature, int viscosity) implements net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributeHandler {
        @Override public net.minecraft.network.chat.Component getName(FluidVariant variant) { return net.minecraft.network.chat.Component.literal(name); }
        @Override public int getAssociatedColor(FluidVariant variant) { return color; }
        @Override public int getTemperature(FluidVariant variant) { return temperature; }
        @Override public int getViscosity(FluidVariant variant, net.minecraft.world.level.Level level) { return viscosity; }
    }
}
