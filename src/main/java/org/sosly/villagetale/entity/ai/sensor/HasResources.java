package org.sosly.villagetale.entity.ai.sensor;

import com.google.common.collect.ImmutableSet;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.ItemStack;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.StorageSearch;
import org.sosly.villagetale.helper.ItemMatcher;

public class HasResources extends VillagerSensor {


    public HasResources() {
        super("has_resource", 200);
    }

    @Override
    protected void doTick(ServerLevel level, Villager villager) {
        List<IWantedItem> requiredResources = ItemMatcher.RESOURCES.getFor(villager);

        if (requiredResources.isEmpty()) {
            return;
        }

        IWantedItem currentWant = villager.getBrain().getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElse(null);
        boolean low = false;
        for (IWantedItem wanted : requiredResources) {
            if (countResources(villager, wanted) > wanted.getMinimum()) {
                continue;
            }
            low = true;
            if (currentWant != null || StorageSearch.request(villager.getBrain(), wanted, level.getGameTime())) {
                break;
            }
        }

        observe(level, villager, low ? "low" : "stocked");
        if (currentWant == null) {
            return;
        }

        int currentCount = countResources(villager, currentWant);
        if (currentCount >= currentWant.getAmount()) {
            villager.getBrain().eraseMemory(MemoryModuleTypes.WANTED_ITEM.get());
        }
    }

    private int countResources(Villager villager, IWantedItem requiredResources) {
        int count = 0;
        for (int i = 0; i < villager.getInventory().getContainerSize(); i++) {
            ItemStack stack = villager.getInventory().getItem(i);
            if (!stack.isEmpty() && requiredResources.getMatcher().test(stack)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    @Override
    public Set<MemoryModuleType<?>> requires() {
        return ImmutableSet.of(
            MemoryModuleTypes.WANTED_ITEM.get(),
            MemoryModuleTypes.COULD_NOT_FIND_ITEM.get(),
            MemoryModuleTypes.ALREADY_SCANNED_STORAGES.get(),
            MemoryModuleTypes.FOUND_ITEM.get()
        );
    }
}
