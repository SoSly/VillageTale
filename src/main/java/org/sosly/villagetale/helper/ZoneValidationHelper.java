package org.sosly.villagetale.helper;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.phys.AABB;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.zone.shape.Cylinder;
import org.sosly.villagetale.zone.shape.Route;

public class ZoneValidationHelper {

    public static Optional<Component> validateSelection(VillageInfo village, LevelHeightAccessor level, IZoneShape shape) {
        AABB bounds = shape.getBounds();
        if (!isValidShape(shape, bounds)) {
            return Optional.of(Component.translatable("villagetale.ledger.invalid_zone"));
        }
        if (!isBoxWithinBoundary(village, bounds) || !isWithinBuildHeight(level, bounds)) {
            return Optional.of(Component.translatable("villagetale.command.zone.outside_boundary"));
        }
        return Optional.empty();
    }

    private static boolean isValidShape(IZoneShape shape, AABB bounds) {
        if (bounds.getXsize() < 1 || bounds.getYsize() < 1 || bounds.getZsize() < 1) {
            return false;
        }
        if (shape instanceof Route route) {
            return !route.getPath().isEmpty();
        }
        if (shape instanceof Cylinder cylinder) {
            return cylinder.getRadius() >= 1 && cylinder.getHeight() >= 1;
        }
        return true;
    }

    private static boolean isWithinBuildHeight(LevelHeightAccessor level, AABB bounds) {
        return bounds.minY >= level.getMinBuildHeight() && bounds.maxY <= level.getMaxBuildHeight();
    }

    public static boolean isPositionWithinBoundary(VillageInfo village, BlockPos pos) {
        if (village == null || pos == null) {
            return false;
        }

        ChunkPos chunk = new ChunkPos(pos);
        return village.containsChunk(chunk);
    }

    public static boolean isBoxWithinBoundary(VillageInfo village, AABB bounds) {
        if (village == null || bounds == null) {
            return false;
        }

        BlockPos min = new BlockPos((int) bounds.minX, (int) bounds.minY, (int) bounds.minZ);
        BlockPos max = new BlockPos((int) bounds.maxX - 1, (int) bounds.maxY - 1, (int) bounds.maxZ - 1);

        if (!isPositionWithinBoundary(village, min)) {
            return false;
        }

        if (!isPositionWithinBoundary(village, max)) {
            return false;
        }

        ChunkPos minChunk = new ChunkPos(min);
        ChunkPos maxChunk = new ChunkPos(max);

        for (int x = minChunk.x; x <= maxChunk.x; x++) {
            for (int z = minChunk.z; z <= maxChunk.z; z++) {
                if (!village.containsChunk(new ChunkPos(x, z))) {
                    return false;
                }
            }
        }

        return true;
    }

    public static boolean isCylinderWithinBoundary(VillageInfo village, BlockPos center, int radius) {
        if (village == null || center == null) {
            return false;
        }

        BlockPos minCorner = center.offset(-radius, 0, -radius);
        BlockPos maxCorner = center.offset(radius, 0, radius);

        ChunkPos minChunk = new ChunkPos(minCorner);
        ChunkPos maxChunk = new ChunkPos(maxCorner);

        for (int x = minChunk.x; x <= maxChunk.x; x++) {
            for (int z = minChunk.z; z <= maxChunk.z; z++) {
                if (!village.containsChunk(new ChunkPos(x, z))) {
                    return false;
                }
            }
        }

        return true;
    }
}
