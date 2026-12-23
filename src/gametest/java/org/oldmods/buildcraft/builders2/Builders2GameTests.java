package org.oldmods.buildcraft.builders2;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.oldmods.buildcraft.energy.MjReceiver;

public final class Builders2GameTests {
    @GameTest(maxTicks = 40)
    public void builderPlacesBlockAndConsumesPower(GameTestHelper helper) {
        BlockPos machine = new BlockPos(1, 2, 1);
        helper.setBlock(machine, Builders2Blocks.BUILDER);
        helper.setBlock(machine.relative(Direction.NORTH), Blocks.AIR);
        BuilderBlockEntity builder = helper.getBlockEntity(machine, BuilderBlockEntity.class);
        builder.setItem(0, new ItemStack(Items.STONE));
        builder.receivePower(BuilderBlockEntity.ACTION_COST, Direction.NORTH, false, false);
        helper.runAfterDelay(8, () -> {
            helper.assertBlockPresent(Blocks.STONE, machine.relative(Direction.NORTH));
            helper.assertValueEqual(builder.getItem(0).getCount(), 0, "Builder consumes one block");
            helper.assertTrue(builder.energy() < BuilderBlockEntity.ACTION_COST, "Builder consumes MJ");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 20)
    public void machinesPersistInventoryAndEnergy(GameTestHelper helper) {
        BlockPos machine = new BlockPos(1, 2, 1);
        helper.setBlock(machine, Builders2Blocks.FILLER);
        FillerBlockEntity filler = helper.getBlockEntity(machine, FillerBlockEntity.class);
        filler.setItem(0, new ItemStack(Items.DIRT, 3));
        filler.receivePower(321 * MjReceiver.MJ, Direction.UP, false, false);
        var nbt = filler.saveWithFullMetadata(helper.getLevel().registryAccess());
        var restored = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(helper.absolutePos(machine), filler.getBlockState(), nbt, helper.getLevel().registryAccess());
        helper.assertTrue(restored instanceof FillerBlockEntity, "Filler data must deserialize");
        FillerBlockEntity loaded = (FillerBlockEntity) restored;
        helper.assertValueEqual(loaded.getItem(0).getCount(), 3, "Inventory persists");
        helper.assertValueEqual(loaded.energy(), 321 * MjReceiver.MJ, "MJ persists");
        helper.succeed();
    }
}
