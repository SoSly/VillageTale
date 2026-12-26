package org.sosly.villagetale.mine;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.structure.StructurePlan;

public record MineTarget(BlockPos pos, BlockPos approach, BlockState missingToolFor) {
    public static MineTarget select(MineWork work, Villager villager) {
        Set<BlockPos> skipped = new HashSet<>();
        BlockState blocked = null;
        for (BlockPos feet : work.access().approaches(work.feet(villager))) {
            for (BlockPos cursor : BlockPos.betweenClosed(feet.offset(-2, -4, -2), feet.offset(2, 4, 2))) {
                BlockState expected = work.plan().expected(cursor);
                if (expected == null || skipped.contains(cursor)) {
                    continue;
                }
                BlockPos pos = cursor.immutable();
                BlockState actual = work.level().getBlockState(pos);
                if (StructurePlan.matches(actual, expected)) {
                    skipped.add(pos);
                    continue;
                }
                BlockState result = actual.isAir() ? expected : Blocks.AIR.defaultBlockState();
                if (!work.canChange(pos, actual, result) || !work.visible(villager, feet, pos)) {
                    continue;
                }
                if (!actual.isAir() && work.tool(villager, actual).isEmpty()) {
                    blocked = actual;
                    skipped.add(pos);
                    continue;
                }
                if (!work.access().safeAfter(feet, pos, result)) {
                    continue;
                }
                return new MineTarget(pos, feet, null);
            }
        }
        return new MineTarget(null, null, blocked);
    }

    public static ItemStack material(Villager villager, BlockState expected) {
        return InventoryHelper.getItem(villager, stack -> stack.is(expected.getBlock().asItem()));
    }
}
