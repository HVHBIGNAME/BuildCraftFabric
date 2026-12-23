package org.oldmods.buildcraft.test;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.oldmods.buildcraft.core.BuildCraftBlocks;
import org.oldmods.buildcraft.energy.MjReceiver;
import org.oldmods.buildcraft.power.PowerKind;
import org.oldmods.buildcraft.power.PowerPipeBlockEntity;

public class PowerGameTests {
    private static final BlockPos POS = new BlockPos(2, 2, 1);

    @GameTest
    public void simulationDoesNotChargePipe(GameTestHelper h) {
        PowerPipeBlockEntity pipe = pipe(h, POS, PowerKind.DIAMOND);
        long offered = 4 * MjReceiver.MJ;
        h.assertValueEqual(pipe.receivePower(offered, Direction.WEST, false, true), pipe.transferLimit(), "Diamond input limit");
        h.assertValueEqual(pipe.energy(), 0L, "Simulation leaves energy unchanged");
        h.assertValueEqual(pipe.receivePower(offered, Direction.WEST, false, false), pipe.transferLimit(), "Committed limit");
        h.assertValueEqual(pipe.energy(), pipe.transferLimit(), "Committed energy");
        h.succeed();
    }

    @GameTest
    public void ironOnlyOutputsThroughFacing(GameTestHelper h) {
        PowerPipeBlockEntity pipe = pipe(h, POS, PowerKind.IRON);
        h.setBlock(POS, pipe.getBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        h.assertValueEqual(pipe.receivePower(MjReceiver.MJ, Direction.EAST, false, false), 0L, "Facing is output-only");
        h.assertValueEqual(pipe.receivePower(MjReceiver.MJ, Direction.WEST, false, false), MjReceiver.MJ, "Other sides accept input");
        h.succeed();
    }

    @GameTest
    public void incompatiblePowerMaterialsDoNotConnect(GameTestHelper h) {
        pipe(h, POS, PowerKind.COBBLESTONE);
        pipe(h, POS.east(), PowerKind.STONE);
        h.assertFalse(h.getBlockState(POS).getValue(org.oldmods.buildcraft.transport.PipeBlock.CONNECTIONS.get(Direction.EAST)),
                "Cobblestone and stone power networks are separate");
        h.succeed();
    }

    private static PowerPipeBlockEntity pipe(GameTestHelper h, BlockPos pos, PowerKind kind) {
        h.setBlock(pos, BuildCraftBlocks.POWER_PIPES.get(kind).defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        return h.getBlockEntity(pos, PowerPipeBlockEntity.class);
    }
}
