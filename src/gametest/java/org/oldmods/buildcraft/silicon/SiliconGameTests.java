package org.oldmods.buildcraft.silicon;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.oldmods.buildcraft.energy.MjReceiver;
import org.oldmods.buildcraft.core.BuildCraftBlocks;

public final class SiliconGameTests {
    @GameTest(maxTicks = 80)
    public void laserConsumesMjAndAssemblyTableProducesOutput(GameTestHelper h) {
        BlockPos tablePos = new BlockPos(1, 2, 1);
        BlockPos laserPos = tablePos.relative(Direction.EAST);
        h.setBlock(tablePos, BuildCraftBlocks.ASSEMBLY_TABLE);
        h.setBlock(laserPos, BuildCraftBlocks.LASER);
        var table = h.getBlockEntity(tablePos, AssemblyTableBlockEntity.class);
        var laser = h.getBlockEntity(laserPos, LaserBlockEntity.class);
        table.setItem(0, new ItemStack(Items.IRON_INGOT));
        laser.receivePower(AssemblyTableBlockEntity.JOB_COST + 10 * MjReceiver.MJ, Direction.UP, false, false);
        h.runAfterDelay(60, () -> {
            h.assertTrue(table.getItem(AssemblyTableBlockEntity.OUTPUT_SLOT).is(Items.IRON_INGOT), "assembly output");
            h.assertTrue(laser.energy() < AssemblyTableBlockEntity.JOB_COST + 10 * MjReceiver.MJ, "laser spends MJ");
            h.succeed();
        });
    }
}
