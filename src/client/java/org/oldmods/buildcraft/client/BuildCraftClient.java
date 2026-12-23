package org.oldmods.buildcraft.client;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import org.oldmods.buildcraft.fabric.BuildCraftBlockEntities;
import org.oldmods.buildcraft.fabric.BuildCraftMenus;
import org.oldmods.buildcraft.oil.BuildCraftFluids;

public final class BuildCraftClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRenderers.register(BuildCraftBlockEntities.PIPE, PipeRenderer::new);
        BlockEntityRenderers.register(BuildCraftBlockEntities.QUARRY, QuarryRenderer::new);
        BlockEntityRenderers.register(BuildCraftBlockEntities.TANK, FluidContentsRenderer::new);
        BlockEntityRenderers.register(BuildCraftBlockEntities.FLUID_PIPE, FluidContentsRenderer::new);
        BlockEntityRenderers.register(BuildCraftBlockEntities.PUMP, FluidContentsRenderer::new);
        MenuScreens.register(BuildCraftMenus.ENGINE, EngineScreen::new);
        OilClient.initialize();
    }
}
