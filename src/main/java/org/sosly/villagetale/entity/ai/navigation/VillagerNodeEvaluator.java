package org.sosly.villagetale.entity.ai.navigation;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraftforge.common.Tags;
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
        BlockState state = level.getBlockState(pos);
        BlockPos below = pos.below();
        BlockState support = level.getBlockState(below);
        boolean climbing = state.is(BlockTags.CLIMBABLE);
        if (support.is(Blocks.SCAFFOLDING) || climbing && support.is(BlockTags.CLIMBABLE)) {
            count = removeDrops(neighbors, count, node.y);
            count = addClimbNode(neighbors, count, below);
        }
        if (climbing && (state.is(Blocks.SCAFFOLDING) || level.getBlockState(pos.above()).is(BlockTags.CLIMBABLE))) {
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
        if (!neighbor.closed && neighbor.costMalus >= 0 && neighbor.type != BlockPathTypes.OPEN) {
            neighbors[count++] = neighbor;
        }
        return count;
    }

    @Override
    protected double getFloorLevel(BlockPos pos) {
        if (level.getBlockState(pos).is(BlockTags.CLIMBABLE)) {
            return pos.getY();
        }
        return super.getFloorLevel(pos);
    }

    @Override
    public BlockPathTypes getBlockPathType(BlockGetter level, int x, int y, int z) {
        if (village != null && !village.containsBlock(x, z)) {
            return BlockPathTypes.BLOCKED;
        }
        BlockPathTypes type = super.getBlockPathType(level, x, y, z);
        if (type == BlockPathTypes.OPEN) {
            BlockPos pos = new BlockPos(x, y, z);
            if (level.getBlockState(pos).is(BlockTags.CLIMBABLE) || level.getBlockState(pos.below()).is(Blocks.SCAFFOLDING)) {
                return BlockPathTypes.WALKABLE;
            }
        }

        if (type == BlockPathTypes.FENCE) {
            BlockPos pos = new BlockPos(x, y, z);
            BlockState blockstate = level.getBlockState(pos);
            Block block = blockstate.getBlock();
            
            if (block instanceof FenceGateBlock || blockstate.is(Tags.Blocks.FENCE_GATES)) {
                return BlockPathTypes.DOOR_WOOD_CLOSED;
            }
        }
        
        return type;
    }
    
    @Override
    protected BlockPathTypes evaluateBlockPathType(BlockGetter level, BlockPos pos, BlockPathTypes pathTypes) {
        BlockPathTypes result = super.evaluateBlockPathType(level, pos, pathTypes);
        
        if (result == BlockPathTypes.DOOR_WOOD_CLOSED && this.canOpenDoors() && this.canPassDoors()) {
            result = BlockPathTypes.WALKABLE_DOOR;
        }
        
        return result;
    }
}
