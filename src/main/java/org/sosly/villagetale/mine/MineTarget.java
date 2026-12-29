package org.sosly.villagetale.mine;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.structure.StructurePlan;

public record MineTarget(BlockPos pos, BlockPos approach, BlockState missingToolFor, IWantedItem missingSupply) {
    public static MineTarget select(MineWork work, Villager villager) {
        IWantedItem supply = work.stairSupply();
        if (supply != null && InventoryHelper.getItem(villager, supply.getMatcher()).isEmpty()) {
            return new MineTarget(null, null, null, supply);
        }
        List<BlockPos> approaches = work.access().approaches(work.feet(villager));
        if (approaches.isEmpty()) {
            return new MineTarget(null, null, null, null);
        }
        List<BlockPos> stairs = work.layout().unfinishedStairs(work.level());
        List<BlockPos> targets = stairs.isEmpty() ? work.layout().chamberOrder() : stairs;
        BlockState blocked = null;
        for (BlockPos pos : targets) {
            BlockState actual = work.level().getBlockState(pos);
            BlockState expected = work.plan().expected(pos);
            if (StructurePlan.matches(actual, expected)) {
                continue;
            }
            BlockState result = actual.isAir() ? expected : Blocks.AIR.defaultBlockState();
            if (!work.canChange(pos, actual, result)) {
                continue;
            }
            for (BlockPos feet : approaches) {
                if (!withinReach(feet, pos) || !work.visible(villager, feet, pos)) {
                    continue;
                }
                if (!actual.isAir() && work.tool(villager, actual).isEmpty()) {
                    blocked = actual;
                    break;
                }
                if (work.access().safeAfter(feet, pos, result)) {
                    return new MineTarget(pos, feet, null, null);
                }
            }
        }
        return new MineTarget(null, null, blocked, null);
    }

    private static boolean withinReach(BlockPos feet, BlockPos pos) {
        return Math.abs(feet.getX() - pos.getX()) <= 2 && Math.abs(feet.getZ() - pos.getZ()) <= 2
                && Math.abs(feet.getY() - pos.getY()) <= 4;
    }

    public static ItemStack material(Villager villager, BlockState expected) {
        return InventoryHelper.getItem(villager, stack -> stack.is(expected.getBlock().asItem()));
    }
}
