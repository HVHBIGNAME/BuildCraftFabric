package org.oldmods.buildcraft.fabric;

import java.util.List;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.LoggerFactory;

import org.oldmods.buildcraft.core.BuildCraft;
import org.oldmods.buildcraft.core.BuildCraftItems;
import org.oldmods.buildcraft.core.BuildCraftBlocks;
import org.oldmods.buildcraft.oil.BuildCraftFluids;
import org.oldmods.buildcraft.builders2.Builders2Blocks;
import org.oldmods.buildcraft.builders2.Builders2BlockEntities;

public final class BuildCraftFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        BuildCraftFluids.initialize();
        List<Item> items = BuildCraftItems.all();
        var blocks = BuildCraftBlocks.all();
        BuildCraftBlockEntities.initialize();
        Builders2BlockEntities.initialize();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, BuildCraft.id("main"),
                FabricCreativeModeTab.builder()
                        .title(Component.translatable("creativeTab.buildcraft"))
                        .icon(() -> new ItemStack(BuildCraftItems.GEAR_DIAMOND))
                        .displayItems((parameters, output) -> {
                            items.forEach(output::accept);
            blocks.forEach(output::accept);
                            Builders2Blocks.all().forEach(output::accept);
                        })
                        .build());
        LoggerFactory.getLogger(BuildCraft.MOD_ID).info("BuildCraft initialized: {} items, {} blocks", items.size(), blocks.size());
    }
}
