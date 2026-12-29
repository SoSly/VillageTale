package org.sosly.villagetale.entity.ai.sensor;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.ItemStack;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.data.FoundItem;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.CraftingOrder;
import org.sosly.villagetale.entity.ai.StorageRoute;
import org.sosly.villagetale.entity.ai.StorageSearch;
import org.sosly.villagetale.helper.ContainerHelper;
import org.sosly.villagetale.zone.VillageStorage.Use;

public class IsItemInStorage extends VillagerSensor {
    public IsItemInStorage() {
        super("is_item_in_storage", 20);
    }

    @Override
    protected void doTick(ServerLevel level, Villager villager) {
        var brain = villager.getBrain();
        StorageSearch.expire(brain, level.getGameTime());
        IWantedItem wanted = brain.getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElse(null);
        if (wanted == null) {
            brain.eraseMemory(MemoryModuleTypes.FOUND_ITEM.get());
            resetObservation();
            return;
        }
        if (brain.hasMemoryValue(MemoryModuleTypes.FOUND_ITEM.get())) {
            return;
        }
        if (StorageSearch.remaining(villager, wanted) == 0) {
            brain.eraseMemory(MemoryModuleTypes.WANTED_ITEM.get());
            return;
        }

        StorageRoute.Stop stop = StorageRoute.next(level, villager, Use.RETRIEVE);
        if (stop == null) {
            CraftingOrder order = CraftingOrder.current(villager);
            boolean ingredient = order != null && order.ingredients().contains(wanted);
            if (!ingredient && !brain.hasMemoryValue(MemoryModuleTypes.ALREADY_SCANNED_STORAGES.get())) {
                return;
            }
            StorageSearch.failed(brain, wanted, level.getGameTime());
            observeNamed(level, villager, "missing", wanted.getDescriptionId());
            if (ingredient) {
                CraftingOrder.cancel(villager);
            }
            return;
        }
        if (!stop.reached(villager.blockPosition())) {
            return;
        }

        List<BlockPos> scanned = new ArrayList<>();
        for (BlockPos pos : stop.containers()) {
            scanned.add(pos);
            ItemStack stack = ContainerHelper.getFirstMatchingItem(level, pos, wanted.getMatcher());
            if (stack.isEmpty()) {
                continue;
            }
            FoundItem found = new FoundItem(pos, BuiltInRegistries.ITEM.getKey(stack.getItem()));
            brain.setMemoryWithExpiry(MemoryModuleTypes.FOUND_ITEM.get(), found, 2400L);
            StorageSearch.found(brain, wanted, stack);
            observeNamed(level, villager, "found", stack.getItem().getDescriptionId());
            break;
        }
        StorageRoute.visited(villager, Use.RETRIEVE, scanned);
    }

    @Override
    public Set<MemoryModuleType<?>> requires() {
        return Set.of(MemoryModuleTypes.WANTED_ITEM.get(), MemoryModuleTypes.ALREADY_SCANNED_STORAGES.get(),
                MemoryModuleTypes.FOUND_ITEM.get(), MemoryModuleTypes.VILLAGE.get(), MemoryModuleTypes.COULD_NOT_FIND_ITEM.get());
    }
}
