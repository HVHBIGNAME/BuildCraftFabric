package org.oldmods.buildcraft.test;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import org.oldmods.buildcraft.builders.QuarryBlockEntity;
import org.oldmods.buildcraft.core.BuildCraftBlocks;
import org.oldmods.buildcraft.energy.MjReceiver;

public class QuarryGameTests {
    private static final BlockPos QUARRY = new BlockPos(0, 3, 1);
    private static final BlockPos OUTPUT = QUARRY.above();
    private static final BlockPos MINED_CHEST = new BlockPos(2, 2, 2);
    private static final BlockPos BEDROCK = new BlockPos(4, 2, 4);

    @GameTest(maxTicks = 160)
    public void quarryUsesLandmarksEnergyAndCollectsContainerContents(GameTestHelper helper) {
        QuarryBlockEntity quarry = setup(helper);
        helper.runAfterDelay(5, () -> {
            helper.assertBlockPresent(Blocks.CHEST, MINED_CHEST);
            helper.assertValueEqual(quarry.energy(), 0L, "No free quarry power");
            helper.assertValueEqual(quarry.receivePower(1000 * MjReceiver.MJ, Direction.UP, true, false), 0L,
                    "Redstone engines cannot run quarries");
            helper.assertValueEqual(quarry.area().width(), 3, "Landmark width");
            helper.assertValueEqual(quarry.area().depth(), 3, "Landmark depth");
            quarry.receivePower(3000 * MjReceiver.MJ, Direction.UP, false, false);
        });
        helper.runAfterDelay(110, () -> {
            helper.assertBlockPresent(Blocks.AIR, MINED_CHEST);
            helper.assertBlockPresent(Blocks.BEDROCK, BEDROCK);
            ChestBlockEntity result = helper.getBlockEntity(OUTPUT, ChestBlockEntity.class);
            helper.assertValueEqual(result.countItem(Items.DIAMOND), 17, "Mined chest contents delivered once");
            helper.assertValueEqual(result.countItem(Items.CHEST), 1, "Mined chest block delivered");
            helper.assertTrue(quarry.energy() < 3000 * MjReceiver.MJ, "Quarry consumes actual MJ");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 160)
    public void quarryContinuesAfterReloadWithoutDuplicatingLoot(GameTestHelper helper) {
        QuarryBlockEntity quarry = setup(helper);
        quarry.receivePower(3000 * MjReceiver.MJ, Direction.UP, false, false);
        helper.runAfterDelay(20, () -> {
            var nbt = quarry.saveWithFullMetadata(helper.getLevel().registryAccess());
            BlockPos absolute = helper.absolutePos(QUARRY);
            BlockEntity restored = BlockEntity.loadStatic(absolute, quarry.getBlockState(), nbt, helper.getLevel().registryAccess());
            helper.assertTrue(restored instanceof QuarryBlockEntity, "Quarry data must deserialize");
            QuarryBlockEntity loaded = (QuarryBlockEntity) restored;
            helper.assertValueEqual(loaded.area(), quarry.area(), "Area persisted");
            helper.assertValueEqual(loaded.cursor(), quarry.cursor(), "Cursor persisted");
            helper.assertValueEqual(loaded.energy(), quarry.energy(), "Energy persisted");
            helper.getLevel().removeBlockEntity(absolute);
            helper.getLevel().setBlockEntity(loaded);
        });
        helper.runAfterDelay(120, () -> {
            helper.assertValueEqual(helper.getBlockEntity(OUTPUT, ChestBlockEntity.class).countItem(Items.DIAMOND), 17,
                    "Reload must not duplicate mined inventory");
            helper.succeed();
        });
    }

    private static QuarryBlockEntity setup(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 3, 1), BuildCraftBlocks.LANDMARK);
        helper.setBlock(new BlockPos(5, 3, 1), BuildCraftBlocks.LANDMARK);
        helper.setBlock(new BlockPos(1, 3, 5), BuildCraftBlocks.LANDMARK);
        for (int x = 2; x <= 4; x++) {
            for (int z = 2; z <= 4; z++) helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
        }
        helper.setBlock(MINED_CHEST, Blocks.CHEST);
        helper.getBlockEntity(MINED_CHEST, ChestBlockEntity.class).setItem(0, new ItemStack(Items.DIAMOND, 17));
        helper.setBlock(BEDROCK, Blocks.BEDROCK);
        helper.setBlock(QUARRY, BuildCraftBlocks.QUARRY);
        helper.setBlock(OUTPUT, Blocks.CHEST);
        return helper.getBlockEntity(QUARRY, QuarryBlockEntity.class);
    }
}
