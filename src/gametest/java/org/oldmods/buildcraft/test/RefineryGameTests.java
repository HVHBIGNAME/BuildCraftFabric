package org.oldmods.buildcraft.test;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import org.oldmods.buildcraft.core.BuildCraftBlocks;
import org.oldmods.buildcraft.energy.MjReceiver;
import org.oldmods.buildcraft.oil.BuildCraftFluids;
import org.oldmods.buildcraft.fluid.TankBlockEntity;
import org.oldmods.buildcraft.refining.RefineryBlockEntity;

public class RefineryGameTests {
    private static final BlockPos POS = new BlockPos(1, 2, 1);
    private static final long BUCKET = FluidConstants.BUCKET;
    private static final FluidVariant OIL = FluidVariant.of(BuildCraftFluids.OIL);
    private static final FluidVariant FUEL = FluidVariant.of(BuildCraftFluids.FUEL);

    @GameTest(maxTicks = 30)
    public void oneBucketOilBecomesFuelForTenMj(GameTestHelper h) {
        h.setBlock(POS, BuildCraftBlocks.REFINERY);
        h.setBlock(POS.east(), BuildCraftBlocks.TANK);
        RefineryBlockEntity refinery = h.getBlockEntity(POS, RefineryBlockEntity.class);
        try (Transaction tx = Transaction.openOuter()) {
            h.assertValueEqual(refinery.storage(Direction.UP).insert(OIL, BUCKET, tx), BUCKET, "Oil accepted");
            tx.commit();
        }
        refinery.receivePower(RefineryBlockEntity.BUCKET_COST, Direction.DOWN, true, false);
        h.runAfterDelay(1, () -> {
            h.assertValueEqual(refinery.amount(), 0L, "Oil consumed");
            h.assertValueEqual(refinery.fuelAmount(), BUCKET, "Fuel produced");
            h.assertValueEqual(refinery.energy(), 0L, "Ten MJ consumed");
        });
        h.runAfterDelay(2, () -> {
            h.assertValueEqual(h.getBlockEntity(POS.east(), TankBlockEntity.class).amount(), BUCKET, "Fuel issued automatically");
            h.succeed();
        });
    }

    @GameTest(maxTicks = 30)
    public void failedCycleIsAtomicAndStateSurvivesReload(GameTestHelper h) {
        h.setBlock(POS, BuildCraftBlocks.REFINERY);
        RefineryBlockEntity refinery = h.getBlockEntity(POS, RefineryBlockEntity.class);
        try (Transaction tx = Transaction.openOuter()) {
            refinery.storage(Direction.UP).insert(OIL, BUCKET, tx);
            tx.commit();
        }
        refinery.receivePower(MjReceiver.MJ, Direction.DOWN, false, false);
        RefineryBlockEntity.tick(h.getLevel(), POS, refinery.getBlockState(), refinery);
        h.assertValueEqual(refinery.amount(), BUCKET, "Insufficient MJ keeps oil");
        h.assertValueEqual(refinery.fuelAmount(), 0L, "Failed cycle makes no fuel");
        var data = refinery.saveWithFullMetadata(h.getLevel().registryAccess());
        var restored = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(POS, refinery.getBlockState(), data, h.getLevel().registryAccess());
        h.assertTrue(restored instanceof RefineryBlockEntity, "Refinery deserializes");
        h.assertValueEqual(((RefineryBlockEntity) restored).amount(), BUCKET, "Oil survives reload");
        h.succeed();
    }
}
