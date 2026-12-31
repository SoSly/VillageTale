package org.sosly.villagetale.entity.ai.navigation;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.sosly.villagetale.data.VillageInfo;

public class VillagerNodeEvaluator extends WalkNodeEvaluator {
    private VillageInfo village;

    @Override
    public void prepare(PathNavigationRegion level, Mob mob) {
        super.prepare(level, mob);
        village = VillagerGroundPathNavigation.villageOf(mob);
    }

    @Override
    public Node getStart() {
        if (mob.onClimbable()) {
            return getStartNode(mob.blockPosition());
        }
        return super.getStart();
    }

    @Override
    public int getNeighbors(Node[] neighbors, Node node) {
        int count = super.getNeighbors(neighbors, node);
        BlockPos pos = node.asBlockPos();
        BlockState state = currentContext.getBlockState(pos);
        BlockPos below = pos.below();
        BlockState support = currentContext.getBlockState(below);
        boolean climbing = state.is(BlockTags.CLIMBABLE);
        if (support.is(Blocks.SCAFFOLDING) || climbing && support.is(BlockTags.CLIMBABLE)) {
            count = removeDrops(neighbors, count, node.y);
            count = addClimbNode(neighbors, count, below);
        }
        if (climbing && (state.is(Blocks.SCAFFOLDING) || currentContext.getBlockState(pos.above()).is(BlockTags.CLIMBABLE))) {
            count = addClimbNode(neighbors, count, pos.above());
        }
        return count;
    }

    private static int removeDrops(Node[] neighbors, int count, int y) {
        for (int i = count - 1; i >= 0; i--) {
            if (neighbors[i].y < y - 1) {
                neighbors[i] = neighbors[--count];
            }
        }
        return count;
    }

    private int addClimbNode(Node[] neighbors, int count, BlockPos pos) {
        Node neighbor = getStartNode(pos);
        if (!neighbor.closed && neighbor.costMalus >= 0 && neighbor.type != PathType.OPEN) {
            neighbors[count++] = neighbor;
        }
        return count;
    }

    @Override
    protected double getFloorLevel(BlockPos pos) {
        if (currentContext.getBlockState(pos).is(BlockTags.CLIMBABLE)) {
            return pos.getY();
        }
        return super.getFloorLevel(pos);
    }

    @Override
    public PathType getPathType(PathfindingContext level, int x, int y, int z) {
        if (village != null && !village.containsBlock(x, z)) {
            return PathType.BLOCKED;
        }
        PathType type = super.getPathType(level, x, y, z);
        if (type == PathType.OPEN) {
            BlockPos pos = new BlockPos(x, y, z);
            if (level.getBlockState(pos).is(BlockTags.CLIMBABLE) || level.getBlockState(pos.below()).is(Blocks.SCAFFOLDING)) {
                return PathType.WALKABLE;
            }
        }

        if (type == PathType.FENCE) {
            BlockPos pos = new BlockPos(x, y, z);
            BlockState blockstate = level.getBlockState(pos);
            Block block = blockstate.getBlock();
            
            if (block instanceof FenceGateBlock || blockstate.is(BlockTags.FENCE_GATES)) {
                return PathType.DOOR_WOOD_CLOSED;
            }
        }
        
        return type;
    }
}
