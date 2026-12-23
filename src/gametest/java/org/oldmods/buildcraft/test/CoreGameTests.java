package org.oldmods.buildcraft.test;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import org.oldmods.buildcraft.core.BuildCraftItems;

public class CoreGameTests {
    private static final BlockPos POS = new BlockPos(1, 1, 1);

    @GameTest
    public void gearProgressionCraftsOneOfEachTier(GameTestHelper helper) {
        assertCrafts(helper, cross(Items.STICK, Items.AIR), BuildCraftItems.GEAR_WOOD);
        assertCrafts(helper, cross(Items.COBBLESTONE, BuildCraftItems.GEAR_WOOD), BuildCraftItems.GEAR_STONE);
        assertCrafts(helper, cross(Items.IRON_INGOT, BuildCraftItems.GEAR_STONE), BuildCraftItems.GEAR_IRON);
        assertCrafts(helper, cross(Items.GOLD_INGOT, BuildCraftItems.GEAR_IRON), BuildCraftItems.GEAR_GOLD);
        assertCrafts(helper, cross(Items.DIAMOND, BuildCraftItems.GEAR_GOLD), BuildCraftItems.GEAR_DIAMOND);
        helper.succeed();
    }

    @GameTest
    public void gearRecipeRejectsSkippedTierAndFilledCorners(GameTestHelper helper) {
        assertNoRecipe(helper, cross(Items.DIAMOND, BuildCraftItems.GEAR_WOOD));
        var items = new ArrayList<>(cross(Items.IRON_INGOT, BuildCraftItems.GEAR_STONE).items());
        items.set(0, new ItemStack(Items.IRON_INGOT));
        assertNoRecipe(helper, CraftingInput.of(3, 3, items));
        helper.succeed();
    }

    @GameTest
    public void wrenchRequiresStoneGearAndThreeIron(GameTestHelper helper) {
        assertCrafts(helper, wrenchRecipe(BuildCraftItems.GEAR_STONE), BuildCraftItems.WRENCH);
        assertNoRecipe(helper, wrenchRecipe(BuildCraftItems.GEAR_WOOD));
        helper.succeed();
    }

    @GameTest
    public void wrenchRotatesFurnaceWithoutLosingInventory(GameTestHelper helper) {
        BlockState original = Blocks.FURNACE.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        helper.setBlock(POS, original);
        FurnaceBlockEntity furnace = helper.getBlockEntity(POS, FurnaceBlockEntity.class);
        furnace.setItem(0, new ItemStack(Items.RAW_IRON, 17));
        Player player = playerWithWrench(helper, GameType.SURVIVAL);

        for (int turn = 0; turn < 4; turn++) {
            helper.assertTrue(useWrench(helper, player).consumesAction(), "Rotation should succeed");
            if (turn == 0) {
                helper.assertBlockProperty(POS, BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
            }
            helper.assertTrue(helper.getBlockEntity(POS, FurnaceBlockEntity.class) == furnace,
                    "Rotation must retain the block entity");
            helper.assertTrue(furnace.getItem(0).is(Items.RAW_IRON) && furnace.getItem(0).getCount() == 17,
                    "Rotation must preserve furnace contents");
        }
        helper.assertBlockState(POS, original);
        helper.assertTrue(player.getMainHandItem().is(BuildCraftItems.WRENCH)
                && player.getMainHandItem().getCount() == 1 && player.getMainHandItem().getDamageValue() == 0,
                "The wrench must not be consumed or damaged");
        helper.succeed();
    }

    @GameTest
    public void hopperCyclesFiveDirectionsWithoutFacingUp(GameTestHelper helper) {
        BlockState original = Blocks.HOPPER.defaultBlockState();
        helper.setBlock(POS, original);
        Player player = playerWithWrench(helper, GameType.SURVIVAL);
        for (int turn = 0; turn < 5; turn++) {
            helper.assertTrue(useWrench(helper, player).consumesAction(), "Hopper should rotate");
            helper.assertFalse(helper.getBlockState(POS).getValue(BlockStateProperties.FACING_HOPPER)
                    == Direction.UP, "A hopper must never face up");
        }
        helper.assertBlockState(POS, original);
        helper.succeed();
    }

    @GameTest
    public void extendedPistonCannotBeRotated(GameTestHelper helper) {
        BlockState original = Blocks.PISTON.defaultBlockState().setValue(BlockStateProperties.EXTENDED, true);
        helper.setBlock(POS, original);
        Player player = playerWithWrench(helper, GameType.SURVIVAL);
        helper.assertTrue(useWrench(helper, player) == InteractionResult.PASS, "Extended piston must be skipped");
        helper.assertBlockState(POS, original);
        helper.succeed();
    }

    @GameTest
    public void unsupportedBlocksAreNotChanged(GameTestHelper helper) {
        helper.setBlock(POS, Blocks.CHEST);
        BlockState original = helper.getBlockState(POS);
        Player player = playerWithWrench(helper, GameType.SURVIVAL);
        helper.assertTrue(useWrench(helper, player) == InteractionResult.PASS, "Chest is not supported yet");
        helper.assertBlockState(POS, original);
        helper.succeed();
    }

    @GameTest
    public void adventureAndSpectatorCannotRotate(GameTestHelper helper) {
        helper.setBlock(POS, Blocks.FURNACE);
        BlockState original = helper.getBlockState(POS);
        for (GameType type : List.of(GameType.ADVENTURE, GameType.SPECTATOR)) {
            Player player = playerWithWrench(helper, type);
            helper.assertFalse(useWrench(helper, player).consumesAction(),
                    "Restricted player must not rotate blocks");
            helper.assertBlockState(POS, original);
        }
        helper.succeed();
    }

    private static Player playerWithWrench(GameTestHelper helper, GameType type) {
        Player player = helper.makeMockPlayer(type);
        // The vanilla mock overrides gameMode() but leaves abilities at their defaults.
        type.updatePlayerAbilities(player.getAbilities());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuildCraftItems.WRENCH));
        return player;
    }

    private static InteractionResult useWrench(GameTestHelper helper, Player player) {
        BlockPos absolutePos = helper.absolutePos(POS);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolutePos), Direction.UP, absolutePos, false);
        return player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    private static CraftingInput cross(Item outside, Item center) {
        return CraftingInput.of(3, 3, List.of(
                ItemStack.EMPTY, new ItemStack(outside), ItemStack.EMPTY,
                new ItemStack(outside), new ItemStack(center), new ItemStack(outside),
                ItemStack.EMPTY, new ItemStack(outside), ItemStack.EMPTY));
    }

    private static CraftingInput wrenchRecipe(Item center) {
        return CraftingInput.of(3, 3, List.of(
                new ItemStack(Items.IRON_INGOT), ItemStack.EMPTY, new ItemStack(Items.IRON_INGOT),
                ItemStack.EMPTY, new ItemStack(center), ItemStack.EMPTY,
                ItemStack.EMPTY, new ItemStack(Items.IRON_INGOT), ItemStack.EMPTY));
    }

    private static void assertCrafts(GameTestHelper helper, CraftingInput input, Item expected) {
        var recipe = helper.getLevel().getServer().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
        helper.assertTrue(recipe.isPresent(), "Expected a loaded crafting recipe for " + expected);
        ItemStack result = recipe.orElseThrow().value().assemble(input);
        helper.assertTrue(result.is(expected) && result.getCount() == 1, "Unexpected crafting result: " + result);
    }

    private static void assertNoRecipe(GameTestHelper helper, CraftingInput input) {
        helper.assertTrue(helper.getLevel().getServer().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).isEmpty(),
                "Invalid ingredients should not match a recipe");
    }
}
