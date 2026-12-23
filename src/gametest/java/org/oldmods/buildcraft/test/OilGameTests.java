package org.oldmods.buildcraft.test;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import org.oldmods.buildcraft.oil.BuildCraftFluids;

public final class OilGameTests {
    @GameTest
    public void bucketsAndSourceBlocksAreRegistered(GameTestHelper h) {
        h.assertTrue(BuildCraftFluids.OIL.getBucket() == BuildCraftFluids.OIL_BUCKET, "Oil bucket mismatch");
        h.assertTrue(BuildCraftFluids.FUEL.getBucket() == BuildCraftFluids.FUEL_BUCKET, "Fuel bucket mismatch");
        h.setBlock(new net.minecraft.core.BlockPos(1, 1, 1), BuildCraftFluids.OIL_BLOCK);
        h.assertTrue(h.getBlockState(new net.minecraft.core.BlockPos(1, 1, 1)).getFluidState().isSource(), "Oil must place as source");
        h.setBlock(new net.minecraft.core.BlockPos(2, 1, 1), Blocks.AIR);
        h.succeed();
    }
}
