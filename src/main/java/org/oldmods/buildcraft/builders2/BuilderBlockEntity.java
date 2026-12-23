package org.oldmods.buildcraft.builders2;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class BuilderBlockEntity extends Builders2MachineBlockEntity {
    public BuilderBlockEntity(BlockPos pos, BlockState state) { super(Builders2BlockEntities.BUILDER, pos, state); }
    public static void tick(Level level, BlockPos pos, BlockState state, BuilderBlockEntity entity) {
        if (level.getGameTime() % 4 != 0) return;
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        BlockPos target = pos.relative(facing);
        ItemStack source = entity.getItem(0);
        if (!level.getBlockState(target).isAir() || source.isEmpty() || !(source.getItem() instanceof BlockItem blockItem)) return;
        if (entity.energy() < ACTION_COST) return;
        if (!blockItem.getBlock().defaultBlockState().canSurvive(level, target) || !level.setBlock(target, blockItem.getBlock().defaultBlockState(), Block.UPDATE_ALL)) return;
        entity.spendActionEnergy();
        source.shrink(1);
        entity.sync();
    }
}
