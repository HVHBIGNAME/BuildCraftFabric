package org.oldmods.buildcraft.test;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import org.oldmods.buildcraft.core.BuildCraftBlocks;
import org.oldmods.buildcraft.energy.EngineBlockEntity;
import org.oldmods.buildcraft.energy.MjReceiver;
import org.oldmods.buildcraft.fluid.PumpBlockEntity;
import static org.oldmods.buildcraft.test.FluidTestSupport.*;

public class PumpGameTests {
    private static final BlockPos SOURCE = new BlockPos(1, 2, 1);
    private static final BlockPos PUMP = SOURCE.above(3);
    private static final long BUCKET = FluidConstants.BUCKET;

    @GameTest(maxTicks = 100)
    public void finiteLavaRequiresTenMjAndSurvivesReload(GameTestHelper h) {
        var pump = setup(h, false, true);
        h.assertValueEqual(pump.receivePower(10 * MjReceiver.MJ, Direction.UP, true, true), 10 * MjReceiver.MJ, "Redstone engine permitted");
        h.assertValueEqual(pump.energy(), 0L, "Energy simulation does not charge pump");
        pump.receivePower(9 * MjReceiver.MJ, Direction.UP, false, false);
        h.runAfterDelay(30, () -> {
            h.assertValueEqual(pump.amount(), 0L, "Insufficient energy does not drain source");
            h.assertTrue(h.getLevel().getFluidState(h.absolutePos(SOURCE)).isSourceOfType(Fluids.LAVA), "Lava remains");
            pump.receivePower(MjReceiver.MJ, Direction.UP, false, false);
        });
        h.runAfterDelay(60, () -> {
            h.assertValueEqual(pump.amount(), BUCKET, "Exactly one bucket drained");
            h.assertValueEqual(pump.energy(), 0L, "Exactly 10 MJ consumed");
            h.assertTrue(h.getLevel().getFluidState(h.absolutePos(SOURCE)).isEmpty(), "Finite lava source removed");
            reload(h, pump);
            var restored = h.getBlockEntity(PUMP, PumpBlockEntity.class);
            h.assertValueEqual(restored.amount(), BUCKET, "Pump fluid survives reload");
            h.assertValueEqual(restored.energy(), 0L, "Pump energy survives reload");
        });
        h.runAfterDelay(80, () -> {
            h.assertValueEqual(h.getBlockEntity(PUMP, PumpBlockEntity.class).amount(), BUCKET, "No duplicate after reload");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 70)
    public void infiniteWaterIsPreservedAndDeliveredToAdjacentTank(GameTestHelper h) {
        var pump = setup(h, true, false);
        var target = tank(h, PUMP.east());
        pump.receivePower(50 * MjReceiver.MJ, Direction.UP, false, false);
        try (Transaction tx = Transaction.openOuter()) {
            h.assertValueEqual(pump.storage(Direction.UP).insert(LAVA, BUCKET, tx), 0L, "Pump storage output-only");
        }
        h.runAfterDelay(45, () -> {
            h.assertValueEqual(target.amount(), 5 * BUCKET, "Five paid buckets delivered");
            h.assertValueEqual(pump.amount(), 0L, "Pump exported buffer");
            h.assertValueEqual(pump.energy(), 0L, "Five buckets cost 50 MJ");
            for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
                h.assertTrue(h.getLevel().getFluidState(h.absolutePos(SOURCE.offset(x, 0, z))).isSourceOfType(Fluids.WATER), "Renewable source preserved");
            }
            h.succeed();
        });
    }

    @GameTest(maxTicks = 90)
    public void blockedOutputStopsPumpingWithoutSpendingEnergy(GameTestHelper h) {
        var pump = setup(h, true, false);
        pump.receivePower(50 * MjReceiver.MJ, Direction.UP, false, false);
        h.runAfterDelay(20, () -> pump.receivePower(50 * MjReceiver.MJ, Direction.UP, false, false));
        h.runAfterDelay(60, () -> {
            h.assertValueEqual(pump.amount(), 9 * BUCKET, "Pump stops after crossing half of the 16-bucket buffer");
            h.assertValueEqual(pump.energy(), 10 * MjReceiver.MJ, "Unused energy retained");
            reload(h, pump);
            var restored = h.getBlockEntity(PUMP, PumpBlockEntity.class);
            h.assertValueEqual(restored.energy(), 10 * MjReceiver.MJ, "Stored MJ retained after load");
            h.succeed();
        });
    }

    @GameTest
    public void obstructedTubeInvalidatesQueuedSource(GameTestHelper h) {
        var pump = setup(h, false, true);
        pump.receivePower(10 * MjReceiver.MJ, Direction.UP, false, false);
        PumpBlockEntity.tick(h.getLevel(), pump.getBlockPos(), pump.getBlockState(), pump);
        h.setBlock(SOURCE.above(), Blocks.STONE);
        PumpBlockEntity.tick(h.getLevel(), pump.getBlockPos(), pump.getBlockState(), pump);
        h.assertValueEqual(pump.amount(), 0L, "Blocked tube cannot drain cached source");
        h.assertValueEqual(pump.energy(), 10 * MjReceiver.MJ, "Failed drain does not consume MJ");
        h.assertTrue(h.getLevel().getFluidState(h.absolutePos(SOURCE)).isSourceOfType(Fluids.LAVA), "Source preserved");
        h.succeed();
    }

    @GameTest(maxTicks = 200)
    public void stirlingEngineDrivesPumpThroughRealMjConnection(GameTestHelper h) {
        var pump = setup(h, true, false);
        var target = tank(h, PUMP.east());
        BlockPos enginePos = PUMP.west();
        h.setBlock(enginePos, BuildCraftBlocks.STIRLING_ENGINE.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        var engine = h.getBlockEntity(enginePos, EngineBlockEntity.class);
        engine.setItem(0, new ItemStack(Items.COAL));
        h.setBlock(enginePos.above(), Blocks.REDSTONE_BLOCK);
        h.runAfterDelay(170, () -> {
            h.assertTrue(target.amount() > 0, "Real engine powered pumping");
            h.assertTrue(pump.energy() >= 0 && pump.energy() <= PumpBlockEntity.ENERGY_CAPACITY, "Energy remains bounded");
            h.succeed();
        });
    }

    private static PumpBlockEntity setup(GameTestHelper h, boolean infinite, boolean lava) {
        int size = infinite ? 2 : 1;
        for (int x = -1; x <= size; x++) for (int z = -1; z <= size; z++) {
            h.setBlock(SOURCE.offset(x, -1, z), Blocks.STONE);
            h.setBlock(SOURCE.offset(x, 0, z), x >= 0 && x < size && z >= 0 && z < size ? (lava ? Blocks.LAVA : Blocks.WATER) : Blocks.STONE);
        }
        h.setBlock(SOURCE.above(), Blocks.AIR);
        h.setBlock(SOURCE.above(2), Blocks.AIR);
        h.setBlock(PUMP, BuildCraftBlocks.PUMP);
        return h.getBlockEntity(PUMP, PumpBlockEntity.class);
    }
}
