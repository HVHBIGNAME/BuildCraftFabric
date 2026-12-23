package org.oldmods.buildcraft.test;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.oldmods.buildcraft.core.BuildCraftBlocks;
import org.oldmods.buildcraft.energy.MjReceiver;
import org.oldmods.buildcraft.fluid.FluidPipeBlockEntity;
import org.oldmods.buildcraft.transport.PipeBlock;
import org.oldmods.buildcraft.transport.PipeKind;
import static org.oldmods.buildcraft.test.FluidTestSupport.*;

public class FluidTransportGameTests {
    private static final BlockPos POS = new BlockPos(2, 2, 1);
    private static final long BUCKET = FluidConstants.BUCKET;

    @GameTest(maxTicks = 200)
    public void woodChargesEnergyOnlyForCommittedFluid(GameTestHelper h) {
        var source = tank(h, POS.west());
        var wood = pipe(h, POS, PipeKind.WOOD);
        var stone = pipe(h, POS.east(), PipeKind.STONE);
        var output = tank(h, POS.east(2));
        fill(source, WATER, 3 * BUCKET + 1);
        h.runAfterDelay(20, () -> {
            h.assertValueEqual(source.amount(), 3 * BUCKET + 1, "No free extraction");
            h.assertValueEqual(wood.receivePower(MjReceiver.MJ, Direction.UP, true, true), MjReceiver.MJ, "Simulated MJ");
            h.assertValueEqual(source.amount(), 3 * BUCKET + 1, "Simulated source unchanged");
            h.assertValueEqual(wood.amount(), 0L, "Simulated pipe unchanged");
            h.assertValueEqual(wood.receivePower(MjReceiver.MJ, Direction.UP, true, false), MjReceiver.MJ, "One MJ per bucket");
        });
        h.runAfterDelay(180, () -> {
            h.assertValueEqual(output.amount(), BUCKET, "Bucket delivered");
            h.assertValueEqual(source.amount(), 2 * BUCKET + 1, "Exact source remainder");
            h.assertValueEqual(wood.amount() + stone.amount(), 0L, "No leftovers or duplicates");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 160)
    public void fullOutputRetainsFluidAndResumesAfterSpaceIsFreed(GameTestHelper h) {
        var pipe = pipe(h, POS, PipeKind.IRON);
        h.setBlock(POS, pipe.getBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        var target = tank(h, POS.east());
        fill(target, WATER, 16 * BUCKET);
        fill(pipe, WATER, BUCKET);
        h.runAfterDelay(50, () -> {
            h.assertValueEqual(pipe.amount(), BUCKET, "Overflow retained");
            drain(target, WATER, BUCKET);
        });
        h.runAfterDelay(110, () -> {
            h.assertValueEqual(pipe.amount(), 0L, "Overflow eventually delivered");
            h.assertValueEqual(target.amount(), 16 * BUCKET, "Total conserved");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void cancelledInsertRestoresRoutingAndFluid(GameTestHelper h) {
        var pipe = pipe(h, POS, PipeKind.STONE);
        var target = tank(h, POS.east());
        try (Transaction tx = Transaction.openOuter()) {
            h.assertValueEqual(pipe.storage(Direction.EAST).insert(WATER, BUCKET, tx), BUCKET, "Probe insert");
        }
        h.assertValueEqual(pipe.amount(), 0L, "Probe rolled back");
        fill(pipe, WATER, BUCKET);
        h.runAfterDelay(65, () -> {
            h.assertValueEqual(target.amount(), BUCKET, "Aborted incoming direction must not block EAST for 60 ticks");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 100)
    public void ironOutputSurvivesReloadWithoutMixing(GameTestHelper h) {
        var pipe = pipe(h, POS, PipeKind.IRON);
        h.setBlock(POS, pipe.getBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        var east = tank(h, POS.east());
        var north = tank(h, POS.north());
        fill(pipe, WATER, BUCKET);
        try (Transaction tx = Transaction.openOuter()) {
            h.assertValueEqual(pipe.storage(Direction.UP).insert(LAVA, BUCKET, tx), 0L, "Pipe rejects mixing");
        }
        h.runAfterDelay(3, () -> reload(h, pipe));
        h.runAfterDelay(70, () -> {
            h.assertValueEqual(east.amount(), BUCKET, "Restored fluid delivered once");
            h.assertValueEqual(north.amount(), 0L, "Iron pipe only uses designated output");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 90)
    public void networksRespectMaterialsAndSandstoneIsolation(GameTestHelper h) {
        var cobble = pipe(h, POS, PipeKind.COBBLESTONE);
        var stone = pipe(h, POS.east(), PipeKind.STONE);
        h.setBlock(POS.west(), BuildCraftBlocks.ITEM_PIPES.get(PipeKind.COBBLESTONE));
        h.assertFalse(cobble.getBlockState().getValue(PipeBlock.CONNECTIONS.get(Direction.EAST)), "Stone/cobble separated");
        h.assertFalse(cobble.getBlockState().getValue(PipeBlock.CONNECTIONS.get(Direction.WEST)), "Item/fluid separated");
        var sand = pipe(h, POS.above(2), PipeKind.SANDSTONE);
        var target = tank(h, POS.above(2).east());
        h.assertTrue(FluidStorage.SIDED.find(h.getLevel(), sand.getBlockPos(), Direction.EAST) == null, "Sandstone not exposed to external storage");
        fill(cobble, WATER, BUCKET);
        fill(sand, WATER, BUCKET);
        h.runAfterDelay(70, () -> {
            h.assertValueEqual(cobble.amount(), BUCKET, "Incompatible neighbor receives nothing");
            h.assertValueEqual(stone.amount(), 0L, "Stone isolated");
            h.assertValueEqual(sand.amount(), BUCKET, "Sandstone retains fluid");
            h.assertValueEqual(target.amount(), 0L, "Sandstone does not fill tanks");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 40)
    public void voidConsumesFluidAtConfiguredRate(GameTestHelper h) {
        var pipe = pipe(h, POS, PipeKind.VOID);
        fill(pipe, LAVA, BUCKET);
        h.runAfterDelay(30, () -> {
            h.assertValueEqual(pipe.amount(), 0L, "Void pipe destroyed fluid");
            h.succeed();
        });
    }

    @GameTest
    public void subMillibucketExtractionDoesNotStrandFluid(GameTestHelper h) {
        var source = tank(h, POS.west());
        var wood = pipe(h, POS, PipeKind.WOOD);
        fill(source, WATER, 1);
        h.assertValueEqual(wood.receivePower(1000, Direction.UP, false, false), 1000L, "Fractional amount charged one milli-MJ");
        h.assertValueEqual(wood.amount(), 1L, "Smallest Fabric unit transferred");
        h.assertValueEqual(source.amount(), 0L, "Source empty");
        h.succeed();
    }
}
