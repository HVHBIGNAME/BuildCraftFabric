package org.oldmods.buildcraft.test;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import org.oldmods.buildcraft.core.BuildCraftBlocks;
import org.oldmods.buildcraft.fluid.FluidBlockEntity;
import org.oldmods.buildcraft.fluid.FluidPipeBlockEntity;
import org.oldmods.buildcraft.fluid.TankBlockEntity;
import org.oldmods.buildcraft.transport.PipeKind;

final class FluidTestSupport {
    static final FluidVariant WATER = FluidVariant.of(Fluids.WATER);
    static final FluidVariant LAVA = FluidVariant.of(Fluids.LAVA);
    private FluidTestSupport() { }
    static TankBlockEntity tank(GameTestHelper h, BlockPos pos) {
        h.setBlock(pos, BuildCraftBlocks.TANK);
        return h.getBlockEntity(pos, TankBlockEntity.class);
    }
    static FluidPipeBlockEntity pipe(GameTestHelper h, BlockPos pos, PipeKind kind) {
        h.setBlock(pos, BuildCraftBlocks.FLUID_PIPES.get(kind).defaultBlockState().setValue(BlockStateProperties.FACING, Direction.WEST));
        return h.getBlockEntity(pos, FluidPipeBlockEntity.class);
    }
    static void fill(FluidBlockEntity entity, FluidVariant fluid, long amount) {
        try (Transaction tx = Transaction.openOuter()) {
            if (entity.storage(Direction.WEST).insert(fluid, amount, tx) != amount) throw new AssertionError("Unable to fill " + entity.getBlockPos());
            tx.commit();
        }
    }
    static void drain(FluidBlockEntity entity, FluidVariant fluid, long amount) {
        try (Transaction tx = Transaction.openOuter()) {
            if (entity.storage(Direction.UP).extract(fluid, amount, tx) != amount) throw new AssertionError("Unable to drain " + entity.getBlockPos());
            tx.commit();
        }
    }
    static void reload(GameTestHelper h, FluidBlockEntity entity) {
        var data = entity.saveWithFullMetadata(h.getLevel().registryAccess());
        var restored = BlockEntity.loadStatic(entity.getBlockPos(), entity.getBlockState(), data, h.getLevel().registryAccess());
        h.assertTrue(restored != null && restored.getClass() == entity.getClass(), "Block entity must deserialize");
        h.getLevel().removeBlockEntity(entity.getBlockPos());
        h.getLevel().setBlockEntity(restored);
    }
}
