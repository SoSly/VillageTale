package org.sosly.villagetale.mine;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import org.sosly.villagetale.structure.StructurePlan;

public final class MineSurvey {
    private static final int MAX_AIR_POCKET = 16;

    private MineSurvey() {}

    public static String obstruction(ServerLevel level, AABB bounds, StructurePlan plan, int entranceY) {
        if (bounds.minY < level.getMinBuildHeight() || bounds.maxY > level.getMaxBuildHeight()) {
            return "depth";
        }
        Set<BlockPos> checked = new HashSet<>();
        for (BlockPos pos : plan.positions()) {
            if (!level.hasChunkAt(pos)) {
                return "unloaded";
            }
            BlockState state = level.getBlockState(pos);
            String hazard = hazard(state);
            if (hazard != null) {
                return hazard;
            }
            if (state.getDestroySpeed(level, pos) < 0) {
                return "unbreakable";
            }
            if (state.isAir() && largePocket(level, pos, checked, entranceY)) {
                return "cave";
            }
        }
        return null;
    }

    public static String hazard(BlockState state) {
        FluidState fluid = state.getFluidState();
        if (state.is(Blocks.WATER) || fluid.is(FluidTags.WATER)) {
            return "water";
        }
        if (state.is(Blocks.LAVA) || fluid.is(FluidTags.LAVA)) {
            return "lava";
        }
        if (state.is(Blocks.SCULK) || state.is(Blocks.SCULK_SENSOR) || state.is(Blocks.CALIBRATED_SCULK_SENSOR)
                || state.is(Blocks.SCULK_VEIN) || state.is(Blocks.SCULK_SHRIEKER) || state.is(Blocks.SCULK_CATALYST)) {
            return "sculk";
        }
        return null;
    }

    static boolean largePocket(LevelReader level, BlockPos start, Set<BlockPos> checked, int entranceY) {
        if (start.getY() >= entranceY || !checked.add(start) || level.canSeeSky(start)) {
            return false;
        }
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        int count = 1;
        while (!queue.isEmpty()) {
            BlockPos current = queue.remove();
            for (Direction direction : Direction.values()) {
                BlockPos adjacent = current.relative(direction);
                if (adjacent.getY() >= entranceY || checked.contains(adjacent)) {
                    continue;
                }
                if (!level.hasChunkAt(adjacent)) {
                    return true;
                }
                if (!level.getBlockState(adjacent).isAir() || level.canSeeSky(adjacent)) {
                    continue;
                }
                if (++count > MAX_AIR_POCKET) {
                    return true;
                }
                queue.add(adjacent);
                checked.add(adjacent);
            }
        }
        return false;
    }
}
