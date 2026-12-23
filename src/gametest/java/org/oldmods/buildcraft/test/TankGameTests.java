package org.oldmods.buildcraft.test;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.oldmods.buildcraft.core.BuildCraftBlocks;
import org.oldmods.buildcraft.core.BuildCraftItems;
import org.oldmods.buildcraft.fluid.FluidInteractions;
import org.oldmods.buildcraft.fluid.TankBlockEntity;
import org.oldmods.buildcraft.transport.PipeKind;
import static org.oldmods.buildcraft.test.FluidTestSupport.*;

public class TankGameTests {
    private static final BlockPos POS = new BlockPos(1, 2, 1);
    private static final long BUCKET = FluidConstants.BUCKET;

    @GameTest
    public void columnFillsBottomFirstAndRejectsMixing(GameTestHelper h) {
        var lower = tank(h, POS);
        var upper = tank(h, POS.above());
        fill(upper, WATER, 20 * BUCKET);
        h.assertValueEqual(lower.amount(), 16 * BUCKET, "Bottom fills first");
        h.assertValueEqual(upper.amount(), 4 * BUCKET, "Overflow fills upper tank");
        h.assertValueEqual(lower.comparatorSignal(), 15, "Full comparator");
        try (Transaction tx = Transaction.openOuter()) {
            h.assertValueEqual(lower.storage(Direction.UP).insert(LAVA, BUCKET, tx), 0L, "No mixing");
            h.assertValueEqual(lower.storage(Direction.UP).insert(WATER, 30 * BUCKET, tx), 12 * BUCKET, "Column capacity");
            h.assertValueEqual(lower.storage(Direction.UP).extract(WATER, 3 * BUCKET, tx), 3 * BUCKET, "Nested extraction");
        }
        h.assertValueEqual(lower.amount() + upper.amount(), 20 * BUCKET, "Aborted operations restore both tanks");
        drain(lower, WATER, 5 * BUCKET);
        h.assertValueEqual(upper.amount(), 0L, "Top empties first");
        h.assertValueEqual(lower.amount(), 15 * BUCKET, "Bottom remainder");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void placingTankBelowExistingFluidBalancesWithoutLoss(GameTestHelper h) {
        var upper = tank(h, POS.above());
        fill(upper, WATER, 10 * BUCKET);
        var lower = tank(h, POS);
        h.runAfterDelay(20, () -> {
            h.assertValueEqual(lower.amount(), 10 * BUCKET, "Fluid settles into new lower tank");
            h.assertValueEqual(upper.amount(), 0L, "Upper tank emptied");
            h.succeed();
        });
    }

    @GameTest
    public void bucketsTransferExactlyAndRespectAdventureMode(GameTestHelper h) {
        var tank = tank(h, POS);
        Player player = player(h, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        h.assertTrue(use(h, player).consumesAction(), "Bucket empties into tank");
        h.assertTrue(player.getMainHandItem().is(Items.BUCKET), "Empty bucket returned");
        h.assertValueEqual(tank.amount(), BUCKET, "One bucket inserted");
        h.assertTrue(use(h, player).consumesAction(), "Empty bucket fills from tank");
        h.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), "Filled bucket returned");
        h.assertValueEqual(tank.amount(), 0L, "No duplicated fluid");
        for (GameType type : List.of(GameType.ADVENTURE, GameType.SPECTATOR)) {
            Player restricted = player(h, type);
            restricted.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
            h.assertFalse(use(h, restricted).consumesAction(), "Restricted interaction rejected");
            h.assertValueEqual(tank.amount(), 0L, "Restricted interaction leaves tank alone");
        }
        h.succeed();
    }

    @GameTest
    public void filledBlockDropRestoresExactlyOnceOnPlacement(GameTestHelper h) {
        var tank = tank(h, POS);
        fill(tank, LAVA, 7 * BUCKET + 1);
        reload(h, tank);
        tank = h.getBlockEntity(POS, TankBlockEntity.class);
        h.assertValueEqual(tank.amount(), 7 * BUCKET + 1, "NBT preserves sub-bucket amount");
        var drops = Block.getDrops(tank.getBlockState(), h.getLevel(), tank.getBlockPos(), tank);
        h.assertValueEqual(drops.size(), 1, "One filled tank item");
        ItemStack drop = drops.getFirst();
        h.assertTrue(drop.has(DataComponents.BLOCK_ENTITY_DATA), "Drop carries fluid data");
        h.setBlock(POS, net.minecraft.world.level.block.Blocks.AIR);
        Player player = player(h, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, drop);
        h.assertTrue(drop.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(h))).consumesAction(), "Filled tank can be placed");
        h.assertValueEqual(h.getBlockEntity(POS, TankBlockEntity.class).amount(), 7 * BUCKET + 1, "Placed tank contents");
        h.assertTrue(player.getMainHandItem().isEmpty(), "Placement consumes carried tank");
        h.succeed();
    }

    @GameTest
    public void fluidRecipesLoadAndRequireSealant(GameTestHelper h) {
        for (var material : List.of(Items.DYE.green(), Items.SLIME_BALL)) {
            var input = CraftingInput.of(1, 1, List.of(new ItemStack(material)));
            var recipe = h.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel());
            h.assertTrue(recipe.isPresent() && recipe.get().value().assemble(input).is(BuildCraftItems.PIPE_SEALANT), "Sealant ingredient " + material);
        }
        for (PipeKind kind : PipeKind.values()) {
            var input = CraftingInput.of(2, 1, List.of(new ItemStack(BuildCraftBlocks.ITEM_PIPES.get(kind)), new ItemStack(BuildCraftItems.PIPE_SEALANT)));
            var recipe = h.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel());
            h.assertTrue(recipe.isPresent() && recipe.get().value().assemble(input).is(BuildCraftBlocks.FLUID_PIPES.get(kind).asItem()), "Sealed pipe " + kind);
            var missing = CraftingInput.of(1, 1, List.of(new ItemStack(BuildCraftBlocks.ITEM_PIPES.get(kind))));
            h.assertTrue(h.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, missing, h.getLevel()).isEmpty(), "Sealant required");
        }
        h.succeed();
    }

    private static Player player(GameTestHelper h, GameType type) {
        Player player = h.makeMockPlayer(type);
        type.updatePlayerAbilities(player.getAbilities());
        return player;
    }
    private static BlockHitResult hit(GameTestHelper h) { return new BlockHitResult(Vec3.atCenterOf(h.absolutePos(POS)), Direction.UP, h.absolutePos(POS), false); }
    private static net.minecraft.world.InteractionResult use(GameTestHelper h, Player player) { return FluidInteractions.use(h.getLevel(), h.absolutePos(POS), player, InteractionHand.MAIN_HAND, hit(h)); }
}
