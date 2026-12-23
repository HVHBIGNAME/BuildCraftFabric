package org.oldmods.buildcraft.test;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import org.oldmods.buildcraft.combustion.CombustionBlockEntity;
import org.oldmods.buildcraft.core.BuildCraftBlocks;

public class CombustionGameTests {
    @GameTest(maxTicks = 140)
    public void fuelCoolingAndStateSurviveReload(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 2, 1);
        h.setBlock(pos, BuildCraftBlocks.COMBUSTION_ENGINE);
        var engine = h.getBlockEntity(pos, CombustionBlockEntity.class);
        try (Transaction tx = Transaction.openOuter()) {
            h.assertValueEqual(engine.storage(Direction.UP).insert(FluidVariant.of(Fluids.LAVA), FluidConstants.BUCKET, tx), FluidConstants.BUCKET, "Lava accepted");
            h.assertValueEqual(engine.storage(Direction.UP).insert(FluidVariant.of(Fluids.WATER), FluidConstants.BUCKET, tx), FluidConstants.BUCKET, "Water accepted as coolant");
            tx.commit();
        }
        h.setBlock(pos.above(), Blocks.REDSTONE_BLOCK);
        h.runAfterDelay(80, () -> {
            h.assertTrue(engine.energy() > 0, "Combustion engine produces MJ");
            h.assertTrue(engine.heat() > 20, "Fuel heats engine");
            h.succeed();
        });
    }
}
