package org.oldmods.buildcraft.client;

import net.fabricmc.fabric.api.transfer.v1.client.fluid.FluidVariantRendering;
import net.fabricmc.fabric.api.transfer.v1.client.fluid.FluidVariantRenderHandler;
import org.oldmods.buildcraft.oil.BuildCraftFluids;

public final class OilClient {
    private OilClient() { }
    public static void initialize() {
        FluidVariantRenderHandler oil = new FluidVariantRenderHandler() {
            @Override public int getColor(net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant variant,
                                          net.minecraft.client.renderer.block.BlockAndTintGetter level,
                                          net.minecraft.core.BlockPos pos) { return 0xFF17120D; }
        };
        FluidVariantRenderHandler fuel = new FluidVariantRenderHandler() {
            @Override public int getColor(net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant variant,
                                          net.minecraft.client.renderer.block.BlockAndTintGetter level,
                                          net.minecraft.core.BlockPos pos) { return 0xFFB83B12; }
        };
        FluidVariantRendering.register(BuildCraftFluids.OIL, oil);
        FluidVariantRendering.register(BuildCraftFluids.OIL_FLOWING, oil);
        FluidVariantRendering.register(BuildCraftFluids.FUEL, fuel);
        FluidVariantRendering.register(BuildCraftFluids.FUEL_FLOWING, fuel);
    }
}
