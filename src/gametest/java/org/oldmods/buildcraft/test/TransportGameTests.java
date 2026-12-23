package org.oldmods.buildcraft.test;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.oldmods.buildcraft.core.BuildCraftBlocks;
import org.oldmods.buildcraft.energy.EngineBlockEntity;
import org.oldmods.buildcraft.energy.MjReceiver;
import org.oldmods.buildcraft.transport.PipeBlockEntity;
import org.oldmods.buildcraft.transport.PipeKind;

public class TransportGameTests {
    private static final BlockPos INPUT = new BlockPos(0, 2, 1);
    private static final BlockPos WOOD = new BlockPos(1, 2, 1);
    private static final BlockPos STONE = new BlockPos(2, 2, 1);
    private static final BlockPos OUTPUT = new BlockPos(3, 2, 1);

    @GameTest
    public void abortedInsertionDoesNotCreateItems(GameTestHelper helper) {
        PipeBlockEntity pipe = pipe(helper, STONE, PipeKind.STONE);
        try (Transaction tx = Transaction.openOuter()) {
            helper.assertValueEqual(pipe.storage(Direction.WEST).insert(ItemVariant.of(Items.DIAMOND), 17, tx), 17L, "Simulated insertion");
        }
        helper.assertTrue(pipe.travellingItems().isEmpty(), "Aborted transaction must restore the queue");
        helper.succeed();
    }

    @GameTest(maxTicks = 180)
    public void woodenPipeNeedsEnergyAndTransportsWithoutLoss(GameTestHelper helper) {
        setupLine(helper);
        ChestBlockEntity source = helper.getBlockEntity(INPUT, ChestBlockEntity.class);
        source.setItem(0, new ItemStack(Items.DIAMOND, 23));
        PipeBlockEntity wood = helper.getBlockEntity(WOOD, PipeBlockEntity.class);
        helper.runAfterDelay(20, () -> {
            helper.assertValueEqual(source.getItem(0).getCount(), 23, "No free extraction");
            helper.assertValueEqual(wood.receivePower(17 * MjReceiver.MJ, Direction.UP, false, true), 17 * MjReceiver.MJ, "Simulated power");
            helper.assertValueEqual(source.getItem(0).getCount(), 23, "Simulation leaves input alone");
            helper.assertTrue(wood.travellingItems().isEmpty(), "Simulation leaves pipe alone");
            helper.assertValueEqual(wood.receivePower(17 * MjReceiver.MJ, Direction.UP, false, false), 17 * MjReceiver.MJ, "Power consumed");
        });
        helper.runAfterDelay(100, () -> {
            helper.assertValueEqual(source.getItem(0).getCount(), 6, "Source remainder");
            helper.assertValueEqual(helper.getBlockEntity(OUTPUT, ChestBlockEntity.class).countItem(Items.DIAMOND), 17, "Delivered items");
            helper.assertTrue(wood.travellingItems().isEmpty(), "Wood queue drained");
            helper.assertTrue(helper.getBlockEntity(STONE, PipeBlockEntity.class).travellingItems().isEmpty(), "Stone queue drained");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 180)
    public void fullInventoryRetainsOverflowUntilSpaceIsAvailable(GameTestHelper helper) {
        PipeBlockEntity pipe = pipe(helper, STONE, PipeKind.STONE);
        helper.setBlock(OUTPUT, Blocks.CHEST);
        ChestBlockEntity target = helper.getBlockEntity(OUTPUT, ChestBlockEntity.class);
        for (int slot = 0; slot < target.getContainerSize(); slot++) target.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        insert(pipe, 17);
        helper.runAfterDelay(70, () -> {
            helper.assertValueEqual(pipe.travellingItems().stream().mapToInt(p -> p.stack.getCount()).sum(), 17, "Overflow retained");
            target.setItem(0, ItemStack.EMPTY);
        });
        helper.runAfterDelay(110, () -> {
            helper.assertValueEqual(target.countItem(Items.DIAMOND), 17, "Retry after space is freed");
            helper.assertTrue(pipe.travellingItems().isEmpty(), "No duplicate packet left behind");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 150)
    public void savedPacketResumesOnceAfterBlockEntityReload(GameTestHelper helper) {
        PipeBlockEntity pipe = pipe(helper, STONE, PipeKind.STONE);
        helper.setBlock(OUTPUT, Blocks.CHEST);
        insert(pipe, 19);
        helper.runAfterDelay(4, () -> {
            var data = pipe.saveWithFullMetadata(helper.getLevel().registryAccess());
            BlockPos absolute = helper.absolutePos(STONE);
            BlockEntity restored = BlockEntity.loadStatic(absolute, pipe.getBlockState(), data, helper.getLevel().registryAccess());
            helper.assertTrue(restored instanceof PipeBlockEntity, "Pipe must deserialize");
            helper.getLevel().removeBlockEntity(absolute);
            helper.getLevel().setBlockEntity(restored);
        });
        helper.runAfterDelay(90, () -> {
            helper.assertValueEqual(helper.getBlockEntity(OUTPUT, ChestBlockEntity.class).countItem(Items.DIAMOND), 19, "Saved items delivered once");
            helper.succeed();
        });
    }

    @GameTest
    public void breakingPipeDropsTravellingItems(GameTestHelper helper) {
        PipeBlockEntity pipe = pipe(helper, STONE, PipeKind.STONE);
        insert(pipe, 13);
        helper.destroyBlock(STONE);
        helper.assertItemEntityCountIs(Items.DIAMOND, STONE, 2, 13);
        helper.succeed();
    }

    @GameTest
    public void incompatibleMaterialsDoNotConnect(GameTestHelper helper) {
        pipe(helper, WOOD, PipeKind.COBBLESTONE);
        pipe(helper, STONE, PipeKind.STONE);
        helper.assertFalse(PipeKind.COBBLESTONE.connectsTo(PipeKind.STONE), "Cobblestone and stone are separate networks");
        helper.assertFalse(PipeKind.WOOD.connectsTo(PipeKind.WOOD), "Two extracting pipes must not connect");
        helper.assertFalse(helper.getBlockState(WOOD).getValue(org.oldmods.buildcraft.transport.PipeBlock.CONNECTIONS.get(Direction.EAST)), "No physical connection");
        helper.succeed();
    }

    @GameTest(maxTicks = 80)
    public void ironPipeUsesOnlyConfiguredOutput(GameTestHelper helper) {
        PipeBlockEntity pipe = pipe(helper, STONE, PipeKind.IRON);
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(STONE), pipe.getBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        helper.setBlock(OUTPUT, Blocks.CHEST);
        helper.setBlock(STONE.north(), Blocks.CHEST);
        insert(pipe, 17);
        helper.runAfterDelay(50, () -> {
            helper.assertValueEqual(helper.getBlockEntity(OUTPUT, ChestBlockEntity.class).countItem(Items.DIAMOND), 17, "Iron output direction");
            helper.assertTrue(helper.getBlockEntity(STONE.north(), ChestBlockEntity.class).isEmpty(), "No leakage through another face");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 50)
    public void voidPipeDestroysItemsInsteadOfDroppingThem(GameTestHelper helper) {
        PipeBlockEntity pipe = pipe(helper, STONE, PipeKind.VOID);
        insert(pipe, 17);
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(pipe.travellingItems().isEmpty(), "Void consumed the packet");
            helper.assertItemEntityNotPresent(Items.DIAMOND);
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 260)
    public void redstoneEnginePowersActualExtraction(GameTestHelper helper) {
        setupLine(helper);
        helper.getBlockEntity(INPUT, ChestBlockEntity.class).setItem(0, new ItemStack(Items.DIAMOND, 10));
        BlockPos engine = WOOD.above();
        helper.setBlock(engine, BuildCraftBlocks.REDSTONE_ENGINE.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN));
        helper.setBlock(engine.above(), Blocks.REDSTONE_BLOCK);
        var storage = ItemStorage.SIDED.find(helper.getLevel(), helper.absolutePos(engine), Direction.DOWN);
        helper.assertTrue(storage == null || !storage.supportsInsertion(), "Redstone engine must not be an item destination");
        helper.runAfterDelay(210, () -> {
            int input = helper.getBlockEntity(INPUT, ChestBlockEntity.class).countItem(Items.DIAMOND);
            int output = helper.getBlockEntity(OUTPUT, ChestBlockEntity.class).countItem(Items.DIAMOND);
            int transit = helper.getBlockEntity(WOOD, PipeBlockEntity.class).travellingItems().stream().mapToInt(p -> p.stack.getCount()).sum()
                    + helper.getBlockEntity(STONE, PipeBlockEntity.class).travellingItems().stream().mapToInt(p -> p.stack.getCount()).sum();
            helper.assertTrue(output > 0, "Engine must deliver items: input=" + input + ", transit=" + transit
                    + ", engine=" + helper.getBlockEntity(engine, EngineBlockEntity.class).saveWithoutMetadata(helper.getLevel().registryAccess())
                    + ", wood=" + helper.getBlockEntity(WOOD, PipeBlockEntity.class).saveWithoutMetadata(helper.getLevel().registryAccess()));
            helper.assertValueEqual(input + output + transit, 10, "Items conserved throughout engine-pipe chain");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void stirlingConsumesFuelOnlyAfterRedstoneSignal(GameTestHelper helper) {
        helper.setBlock(WOOD, BuildCraftBlocks.STIRLING_ENGINE);
        EngineBlockEntity engine = helper.getBlockEntity(WOOD, EngineBlockEntity.class);
        engine.setItem(0, new ItemStack(Items.COAL, 2));
        helper.runAfterDelay(10, () -> {
            helper.assertValueEqual(engine.getItem(0).getCount(), 2, "Unpowered engine preserves fuel");
            helper.assertValueEqual(engine.energy(), 0L, "Unpowered engine produces no energy");
            helper.setBlock(WOOD.above(), Blocks.REDSTONE_BLOCK);
        });
        helper.runAfterDelay(30, () -> {
            helper.assertValueEqual(engine.getItem(0).getCount(), 1, "Only one fuel item consumed");
            helper.assertTrue(engine.burnTime() > 0 && engine.energy() > 0, "Fuel burns into MJ");
            helper.succeed();
        });
    }

    private static PipeBlockEntity pipe(GameTestHelper helper, BlockPos pos, PipeKind kind) {
        helper.setBlock(pos, BuildCraftBlocks.ITEM_PIPES.get(kind).defaultBlockState().setValue(BlockStateProperties.FACING, Direction.WEST));
        return helper.getBlockEntity(pos, PipeBlockEntity.class);
    }

    private static void setupLine(GameTestHelper helper) {
        helper.setBlock(INPUT, Blocks.CHEST);
        pipe(helper, WOOD, PipeKind.WOOD);
        pipe(helper, STONE, PipeKind.STONE);
        helper.setBlock(OUTPUT, Blocks.CHEST);
    }

    private static void insert(PipeBlockEntity pipe, int count) {
        try (Transaction tx = Transaction.openOuter()) {
            if (pipe.storage(Direction.WEST).insert(ItemVariant.of(Items.DIAMOND), count, tx) != count) throw new AssertionError("Insertion failed");
            tx.commit();
        }
    }
}
