package org.sosly.villagetale.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.entity.Villager;

public interface ConstructionSite {
    IVillageZone zone();
    StructurePlan plan();
    ItemStack tool(Villager villager, BlockState state);
    boolean safe(Villager villager, BlockPos target, BlockState result);
}
