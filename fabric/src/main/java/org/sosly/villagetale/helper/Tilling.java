package org.sosly.villagetale.helper;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class Tilling {
    private Tilling() {}

    @Nullable
    public static BlockState result(Level level, BlockPos pos, BlockState state, ItemStack tool, boolean simulate) {
        if (!tool.is(ItemTags.HOES)) {
            return null;
        }
        if (state.is(Blocks.ROOTED_DIRT)) {
            if (!simulate && !level.isClientSide) {
                Block.popResourceFromFace(level, pos, Direction.UP, new ItemStack(Items.HANGING_ROOTS));
            }
            return Blocks.DIRT.defaultBlockState();
        }
        if (!level.getBlockState(pos.above()).isAir()) {
            return null;
        }
        if (state.is(Blocks.COARSE_DIRT)) {
            return Blocks.DIRT.defaultBlockState();
        }
        if (state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT_PATH)) {
            return Blocks.FARMLAND.defaultBlockState();
        }
        return null;
    }
}
