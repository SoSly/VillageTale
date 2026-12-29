package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.data.FoundItem;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.StorageSearch;
import org.sosly.villagetale.helper.ContainerHelper;
import org.sosly.villagetale.zone.VillageStorage.Use;

public class GetFromContainer extends UseStorage {
    private FoundItem found;
    private IWantedItem wanted;

    public GetFromContainer() {
        super("get_from_container", ImmutableMap.of(
            MemoryModuleTypes.FOUND_ITEM.get(), MemoryStatus.VALUE_PRESENT,
            MemoryModuleTypes.WANTED_ITEM.get(), MemoryStatus.VALUE_PRESENT,
            MemoryModuleTypes.VILLAGE.get(), MemoryStatus.VALUE_PRESENT,
            MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT
        ), 100, Use.RETRIEVE);
    }

    @Override
    protected BlockPos select(ServerLevel level, Villager villager) {
        found = villager.getBrain().getMemory(MemoryModuleTypes.FOUND_ITEM.get()).orElseThrow();
        wanted = villager.getBrain().getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElseThrow();
        return found.containerPos();
    }

    @Override
    protected boolean pending(Villager villager) {
        return villager.getBrain().getMemory(MemoryModuleTypes.FOUND_ITEM.get()).orElse(null) == found
                && villager.getBrain().getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElse(null) == wanted;
    }

    @Override
    protected void transfer(ServerLevel level, Villager villager, BlockPos pos) {
        int remaining = StorageSearch.remaining(villager, wanted);
        int taken = ContainerHelper.takeMatchingItem(level, pos, wanted.getMatcher(), remaining, villager.getInventory());
        recordItemTransfer(villager, taken);
        if (taken == remaining || ContainerHelper.hasMatchingItem(level, pos, wanted.getMatcher())) {
            villager.getBrain().eraseMemory(MemoryModuleTypes.WANTED_ITEM.get());
        }
    }

    @Override
    protected void onStop(ServerLevel level, Villager villager, long gameTime) {
        super.onStop(level, villager, gameTime);
        var brain = villager.getBrain();
        if (brain.getMemory(MemoryModuleTypes.FOUND_ITEM.get()).orElse(null) == found) {
            brain.eraseMemory(MemoryModuleTypes.FOUND_ITEM.get());
        }
        found = null;
        wanted = null;
    }
}
