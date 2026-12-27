package org.sosly.villagetale.mine;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.sosly.villagetale.zone.type.MineEntrance;

public final class MineAccess {
    private final BlockGetter level;
    private final AABB bounds;
    private final BlockPos landing;

    public MineAccess(BlockGetter level, AABB bounds, BlockPos landing) {
        this.level = level;
        this.bounds = bounds;
        this.landing = landing;
    }

    public BlockPos viaEntrance(Direction travel, BlockPos feet, BlockPos goal) {
        BlockPos top = landing.relative(travel);
        if (!(level.getBlockState(top).getBlock() instanceof StairBlock)) {
            return feet.equals(landing.above()) ? goal : landing.above();
        }
        BlockPos entry = top.above();
        if (!feet.equals(entry)) {
            return entry;
        }

        BlockPos step = entry;
        for (int i = 0; i < MineLayout.HEIGHT && step.getY() > goal.getY(); i++) {
            BlockPos next = step.relative(travel).below();
            if (!walkable(next, null, null) || !clearsStep(step, next, null, null)) {
                break;
            }
            step = next;
        }
        return step.equals(entry) ? goal : step;
    }

    public List<BlockPos> approaches(BlockPos worker) {
        List<BlockPos> positions = new ArrayList<>(connected(null, null));
        positions.sort(Comparator.comparingDouble(worker::distSqr));
        return positions;
    }

    public boolean safeAfter(BlockPos feet, BlockPos target, BlockState result) {
        if (feet.below().equals(target) || feet.equals(target) || feet.above().equals(target)) {
            return false;
        }
        return connected(target, result).contains(feet);
    }

    private Set<BlockPos> connected(BlockPos changed, BlockState result) {
        // Flood from the exit, not the worker: a reachable dead end isn't a safe work position.
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        BlockPos entry = landing.above();
        if (!walkable(entry, changed, result)) {
            return seen;
        }
        queue.add(entry);
        seen.add(entry);
        while (!queue.isEmpty()) {
            enqueueNeighbors(queue.remove(), changed, result, seen, queue);
        }
        return seen;
    }

    private void enqueueNeighbors(BlockPos feet, BlockPos changed, BlockState result, Set<BlockPos> seen, ArrayDeque<BlockPos> queue) {
        for (Direction direction : MineEntrance.DIRECTIONS) {
            BlockPos next = feet.relative(direction);
            if (next.getX() < bounds.minX || next.getX() >= bounds.maxX || next.getZ() < bounds.minZ || next.getZ() >= bounds.maxZ) {
                continue;
            }
            for (int step = -1; step <= 1; step++) {
                BlockPos pos = next.above(step);
                if (pos.getY() < bounds.minY || pos.getY() > bounds.maxY + 1 || seen.contains(pos)) {
                    continue;
                }
                if (!walkable(pos, changed, result) || !clearsStep(feet, pos, changed, result)) {
                    continue;
                }
                seen.add(pos);
                queue.add(pos);
            }
        }
    }

    private boolean clearsStep(BlockPos from, BlockPos to, BlockPos changed, BlockState result) {
        if (from.getY() == to.getY()) {
            return true;
        }
        BlockPos lower = from.getY() < to.getY() ? from : to;
        return open(lower.above(2), changed, result);
    }

    private boolean walkable(BlockPos pos, BlockPos changed, BlockState result) {
        BlockPos floor = pos.below();
        BlockState support = floor.equals(changed) ? result : level.getBlockState(floor);
        if (!(support.getBlock() instanceof StairBlock) && !support.isFaceSturdy(level, floor, Direction.UP)) {
            return false;
        }
        return open(pos, changed, result) && open(pos.above(), changed, result);
    }

    private boolean open(BlockPos pos, BlockPos changed, BlockState result) {
        BlockState state = pos.equals(changed) ? result : level.getBlockState(pos);
        if (state.isAir()) {
            return true;
        }
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty()
                && !state.is(BlockTags.FIRE) && MineSurvey.hazard(state) == null;
    }
}
