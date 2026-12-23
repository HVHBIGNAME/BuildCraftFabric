package org.oldmods.buildcraft.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import org.oldmods.buildcraft.client.EngineScreen;
import org.oldmods.buildcraft.core.BuildCraftBlocks;
import org.oldmods.buildcraft.energy.EngineBlockEntity;
import org.oldmods.buildcraft.energy.MjReceiver;
import org.oldmods.buildcraft.builders.QuarryBlockEntity;
import org.oldmods.buildcraft.transport.PipeKind;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.world.level.material.Fluids;
import org.oldmods.buildcraft.fluid.TankBlockEntity;
import org.oldmods.buildcraft.fluid.PumpBlockEntity;

public class ClientSmokeTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            int y = world.getServer().computeOnServer(server -> server.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
            BlockPos enginePos = new BlockPos(1, y + 1, 0);
            world.getServer().runOnServer(server -> {
                var level = server.overworld();
                level.setBlockAndUpdate(new BlockPos(0, y, 0), Blocks.CHEST.defaultBlockState());
                ((ChestBlockEntity) level.getBlockEntity(new BlockPos(0, y, 0))).setItem(0, new ItemStack(Items.DIAMOND, 64));
                level.setBlockAndUpdate(new BlockPos(1, y, 0), BuildCraftBlocks.ITEM_PIPES.get(PipeKind.WOOD).defaultBlockState().setValue(BlockStateProperties.FACING, Direction.WEST));
                for (int x = 2; x <= 4; x++) level.setBlockAndUpdate(new BlockPos(x, y, 0), BuildCraftBlocks.ITEM_PIPES.get(PipeKind.STONE).defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(5, y, 0), Blocks.CHEST.defaultBlockState());
                level.setBlockAndUpdate(enginePos, BuildCraftBlocks.STIRLING_ENGINE.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN));
                ((EngineBlockEntity) level.getBlockEntity(enginePos)).setItem(0, new ItemStack(Items.COAL, 64));
                level.setBlockAndUpdate(enginePos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                BlockPos quarry = new BlockPos(11, y, 0);
                level.setBlockAndUpdate(quarry, BuildCraftBlocks.QUARRY.defaultBlockState());
                ((QuarryBlockEntity) level.getBlockEntity(quarry)).receivePower(10_000 * MjReceiver.MJ, Direction.UP, false, false);
                level.setBlockAndUpdate(new BlockPos(19, y + 6, -2), Blocks.STONE.defaultBlockState());
                for (int dy = 0; dy < 2; dy++) level.setBlockAndUpdate(new BlockPos(0, y + dy, 4), BuildCraftBlocks.TANK.defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(0, y, 7), BuildCraftBlocks.TANK.defaultBlockState());
                try (Transaction tx = Transaction.openOuter()) {
                    ((TankBlockEntity) level.getBlockEntity(new BlockPos(0, y, 4))).storage(Direction.UP).insert(FluidVariant.of(Fluids.WATER), 20 * FluidConstants.BUCKET, tx);
                    ((TankBlockEntity) level.getBlockEntity(new BlockPos(0, y, 7))).storage(Direction.UP).insert(FluidVariant.of(Fluids.LAVA), 4 * FluidConstants.BUCKET, tx);
                    tx.commit();
                }
                level.setBlockAndUpdate(new BlockPos(1, y, 4), BuildCraftBlocks.FLUID_PIPES.get(PipeKind.WOOD).defaultBlockState().setValue(BlockStateProperties.FACING, Direction.WEST));
                for (int x = 2; x <= 3; x++) level.setBlockAndUpdate(new BlockPos(x, y, 4), BuildCraftBlocks.FLUID_PIPES.get(PipeKind.GOLD).defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(4, y, 4), BuildCraftBlocks.TANK.defaultBlockState());
                BlockPos fluidEngine = new BlockPos(1, y + 1, 4);
                level.setBlockAndUpdate(fluidEngine, BuildCraftBlocks.STIRLING_ENGINE.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN));
                ((EngineBlockEntity) level.getBlockEntity(fluidEngine)).setItem(0, new ItemStack(Items.COAL, 64));
                level.setBlockAndUpdate(fluidEngine.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                BlockPos source = new BlockPos(6, y, 4);
                level.setBlockAndUpdate(source.below(), Blocks.STONE.defaultBlockState());
                for (Direction side : Direction.Plane.HORIZONTAL) level.setBlockAndUpdate(source.relative(side), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(source, Blocks.WATER.defaultBlockState());
                for (int dy = 1; dy <= 2; dy++) level.setBlockAndUpdate(source.above(dy), Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(source.above(3), BuildCraftBlocks.PUMP.defaultBlockState());
                ((PumpBlockEntity) level.getBlockEntity(source.above(3))).receivePower(10 * MjReceiver.MJ, Direction.UP, false, false);
                level.setBlockAndUpdate(new BlockPos(5, y + 2, -2), Blocks.STONE.defaultBlockState());
            });
            world.getServer().runCommand("tp @a 7 " + y + " -6 40 8");
            context.waitTicks(100);
            context.takeScreenshot("buildcraft-transport");
            world.getServer().runCommand("tp @a 19 " + (y + 7) + " -2 45 25");
            context.waitTicks(10);
            context.takeScreenshot("buildcraft-quarry");
            world.getServer().runCommand("tp @a 5 " + (y + 3) + " -2 30 20");
            context.waitTicks(80);
            context.runOnClient(client -> {
                var target = (TankBlockEntity) client.level.getBlockEntity(new BlockPos(4, y, 4));
                if (target == null || target.amount() <= 0 || !target.fluid().isOf(Fluids.WATER)) throw new AssertionError("Transported water did not synchronize to client");
                var lava = (TankBlockEntity) client.level.getBlockEntity(new BlockPos(0, y, 7));
                if (lava == null || lava.amount() != 4 * FluidConstants.BUCKET || !lava.fluid().isOf(Fluids.LAVA)) throw new AssertionError("Lava tank did not synchronize");
            });
            context.takeScreenshot("buildcraft-fluids");
            world.getServer().runCommand("tp @a 1 " + (y + 1) + " -2");
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                player.openMenu((EngineBlockEntity) server.overworld().getBlockEntity(enginePos));
            });
            context.waitForScreen(EngineScreen.class);
            context.waitTicks(5);
            context.takeScreenshot("buildcraft-engine-ui");
            context.runOnClient(client -> {
                EngineScreen screen = (EngineScreen) client.gui.screen();
                if (screen.getMenu().fuelPercent() <= 0) throw new AssertionError("Engine fuel did not synchronize to client");
                client.player.closeContainer();
            });
        }
    }
}
