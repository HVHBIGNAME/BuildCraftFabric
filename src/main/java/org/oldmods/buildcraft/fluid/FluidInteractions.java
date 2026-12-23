package org.oldmods.buildcraft.fluid;

import java.util.List;

import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorageUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;

public final class FluidInteractions {
    private FluidInteractions() { }

    public static InteractionResult use(Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (ContainerItemContext.forPlayerInteraction(player, hand).find(FluidStorage.ITEM) == null) return InteractionResult.PASS;
        if (!player.mayBuild() || player.isSpectator() || !level.mayInteract(player, pos)) return InteractionResult.FAIL;
        if (!(level.getBlockEntity(pos) instanceof FluidBlockEntity entity)) return InteractionResult.PASS;
        var storage = entity.storage(hit.getDirection());
        if (storage == null) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        return FluidStorageUtil.interactWithFluidStorage(storage, player, hand) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    public static List<ItemStack> preserveContents(List<ItemStack> drops, LootParams.Builder context) {
        if (context.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof FluidBlockEntity entity && entity.amount() > 0) {
            CompoundTag data = new CompoundTag();
            data.put("fluid", entity.saveWithoutMetadata(context.getLevel().registryAccess()).getCompound("fluid").orElseThrow());
            for (ItemStack drop : drops) {
                if (drop.is(entity.getBlockState().getBlock().asItem())) {
                    drop.set(DataComponents.BLOCK_ENTITY_DATA, TypedEntityData.of(entity.getType(), data));
                }
            }
        }
        return drops;
    }
}
