/* Copyright (c) 2016 SpaceToad and the BuildCraft team
 * Copyright (c) 2026 OldModsPort contributors
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package org.oldmods.buildcraft.core.item;

import java.util.List;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import org.oldmods.buildcraft.core.BuildCraft;

public final class WrenchRotation {
    public static final TagKey<Block> ROTATABLE = TagKey.create(Registries.BLOCK, BuildCraft.id("wrench_rotatable"));

    private static final List<Direction> HORIZONTAL = List.of(
            Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH);
    private static final List<Direction> FACING = List.of(
            Direction.EAST, Direction.SOUTH, Direction.DOWN, Direction.WEST, Direction.NORTH, Direction.UP);
    private static final List<Direction> HOPPER = List.of(
            Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.DOWN);

    private WrenchRotation() {
    }

    public static BlockState rotate(BlockState state) {
        if (!state.is(ROTATABLE)) {
            return state;
        }
        if (state.getBlock() instanceof PistonBaseBlock && state.getValue(BlockStateProperties.EXTENDED)) {
            return state;
        }
        if (state.getBlock() instanceof HopperBlock) {
            return cycle(state, HopperBlock.FACING, HOPPER);
        }
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return cycle(state, BlockStateProperties.HORIZONTAL_FACING, HORIZONTAL);
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            return cycle(state, BlockStateProperties.FACING, FACING);
        }
        return state;
    }

    private static BlockState cycle(BlockState state, EnumProperty<Direction> property, List<Direction> order) {
        int next = (order.indexOf(state.getValue(property)) + 1) % order.size();
        return state.setValue(property, order.get(next));
    }
}
