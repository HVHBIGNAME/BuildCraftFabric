package org.oldmods.buildcraft.builders;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.oldmods.buildcraft.core.BuildCraftBlocks;

public record QuarryArea(int minX, int minZ, int maxX, int maxZ, int topY) {
    public QuarryArea {
        if (minX > maxX || minZ > maxZ || (long) maxX - minX >= 64 || (long) maxZ - minZ >= 64) {
            throw new IllegalArgumentException("Invalid quarry area");
        }
    }

    public int width() { return maxX - minX + 1; }
    public int depth() { return maxZ - minZ + 1; }

    public BlockPos position(long cursor) {
        long layer = (long) width() * depth();
        int row = (int) (cursor % layer) / width();
        int column = (int) (cursor % width());
        return new BlockPos((row % 2 == 0 ? minX + column : maxX - column),
                topY - (int) (cursor / layer), minZ + row);
    }

    public static QuarryArea discover(Level level, BlockPos quarry, Direction forward) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos marker = quarry.relative(side);
            if (!isMarker(level, marker)) continue;
            Optional<BlockPos> x = findMarker(level, marker, Direction.EAST).or(() -> findMarker(level, marker, Direction.WEST));
            Optional<BlockPos> z = findMarker(level, marker, Direction.SOUTH).or(() -> findMarker(level, marker, Direction.NORTH));
            if (x.isPresent() && z.isPresent()) {
                int minX = Math.min(marker.getX(), x.get().getX()) + 1;
                int maxX = Math.max(marker.getX(), x.get().getX()) - 1;
                int minZ = Math.min(marker.getZ(), z.get().getZ()) + 1;
                int maxZ = Math.max(marker.getZ(), z.get().getZ()) - 1;
                if (minX <= maxX && minZ <= maxZ) return new QuarryArea(minX, minZ, maxX, maxZ, quarry.getY() - 1);
            }
        }
        BlockPos center = quarry.relative(forward, 6);
        return new QuarryArea(center.getX() - 4, center.getZ() - 4, center.getX() + 4, center.getZ() + 4, quarry.getY() - 1);
    }

    private static boolean isMarker(Level level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.getBlockState(pos).is(BuildCraftBlocks.LANDMARK);
    }

    private static Optional<BlockPos> findMarker(Level level, BlockPos start, Direction side) {
        for (int distance = 2; distance <= 64; distance++) {
            BlockPos pos = start.relative(side, distance);
            if (!level.hasChunkAt(pos)) return Optional.empty();
            if (isMarker(level, pos)) return Optional.of(pos);
        }
        return Optional.empty();
    }
}
