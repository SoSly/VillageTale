package org.sosly.villagetale.helper;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;

public final class Tilling {
    private Tilling() {}

    @Nullable
    public static BlockState result(Level level, BlockPos pos, BlockState state, ItemStack tool, boolean simulate) {
        UseOnContext context = new UseOnContext(level, null, InteractionHand.MAIN_HAND, tool,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        return state.getToolModifiedState(context, ItemAbilities.HOE_TILL, simulate);
    }
}
