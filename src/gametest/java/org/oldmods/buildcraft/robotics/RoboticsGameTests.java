package org.oldmods.buildcraft.robotics;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import org.oldmods.buildcraft.core.BuildCraftBlocks;

public final class RoboticsGameTests {
    private static final BlockPos PLANNER = new BlockPos(1, 2, 1);

    @GameTest
    public void plannerStoresCornersAndSignalsConfiguredZone(GameTestHelper helper) {
        helper.setBlock(PLANNER, BuildCraftBlocks.ZONE_PLANNER);
        ZonePlannerBlockEntity planner = helper.getBlockEntity(PLANNER, ZonePlannerBlockEntity.class);
        planner.setCornerA(helper.absolutePos(new BlockPos(0, 0, 0)));
        planner.setCornerB(helper.absolutePos(new BlockPos(2, 1, 3)));
        helper.assertTrue(planner.isConfigured(), "Two corners configure a zone");
        helper.assertValueEqual(planner.workingZone().orElseThrow().volume(), 24L, "Zone volume");
        helper.assertValueEqual(planner.comparatorOutput(), 1, "Comparator reports a small zone");
        helper.succeed();
    }

    @GameTest
    public void plannerPersistsRadiusZone(GameTestHelper helper) {
        helper.setBlock(PLANNER, BuildCraftBlocks.ZONE_PLANNER);
        ZonePlannerBlockEntity planner = helper.getBlockEntity(PLANNER, ZonePlannerBlockEntity.class);
        planner.setCornerA(helper.absolutePos(new BlockPos(3, 4, 3)));
        planner.setRadius(2);
        var tag = planner.saveWithFullMetadata(helper.getLevel().registryAccess());
        var restored = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(
                helper.absolutePos(PLANNER), planner.getBlockState(), tag, helper.getLevel().registryAccess());
        helper.assertTrue(restored instanceof ZonePlannerBlockEntity, "Planner data must deserialize");
        ZonePlannerBlockEntity loaded = (ZonePlannerBlockEntity) restored;
        helper.assertValueEqual(loaded.radius(), 2, "Radius persisted");
        helper.assertValueEqual(loaded.workingZone().orElseThrow().volume(), 125L, "Radius zone persisted");
        helper.succeed();
    }
}
