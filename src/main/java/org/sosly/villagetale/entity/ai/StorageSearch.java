package org.sosly.villagetale.entity.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.item.ItemStack;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.data.TimedWantedItem;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;

public final class StorageSearch {
    private static final long COOLDOWN = 18000L;

    private StorageSearch() {
    }

    public static boolean request(Brain<Villager> brain, IWantedItem item, long now) {
        if (isOnCooldown(brain, item, now)) {
            return false;
        }
        IWantedItem active = brain.getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElse(null);
        if (active != null && active.getAmount() == item.getAmount() && active.getSearchKey().equals(item.getSearchKey())) {
            return true;
        }
        brain.setMemoryWithExpiry(MemoryModuleTypes.WANTED_ITEM.get(), item, 2400L);
        brain.eraseMemory(MemoryModuleTypes.ALREADY_SCANNED_STORAGES.get());
        brain.eraseMemory(MemoryModuleTypes.FOUND_ITEM.get());
        return true;
    }

    public static boolean isOnCooldown(Brain<Villager> brain, IWantedItem item, long now) {
        return failures(brain).stream().anyMatch(failure -> !failure.isExpired(now) && failure.matches(item));
    }

    public static void failed(Brain<Villager> brain, IWantedItem item, long now) {
        brain.eraseMemory(MemoryModuleTypes.WANTED_ITEM.get());
        brain.eraseMemory(MemoryModuleTypes.ALREADY_SCANNED_STORAGES.get());
        if (isOnCooldown(brain, item, now)) {
            return;
        }
        List<TimedWantedItem> updated = new ArrayList<>(failures(brain));
        updated.removeIf(failure -> failure.isExpired(now));
        updated.add(new TimedWantedItem(item, now + COOLDOWN));
        brain.setMemoryWithExpiry(MemoryModuleTypes.COULD_NOT_FIND_ITEM.get(), updated, COOLDOWN);
    }

    public static void found(Brain<Villager> brain, IWantedItem item, ItemStack stack) {
        forget(brain, failure -> failure.matches(item) || failure.getItem().getMatcher().test(stack));
    }

    public static int remaining(Villager villager, IWantedItem wanted) {
        int remaining = wanted.getAmount();
        var inventory = villager.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && wanted.getMatcher().test(stack)) {
                remaining -= stack.getCount();
            }
        }
        return Math.max(0, remaining);
    }

    public static void expire(Brain<Villager> brain, long now) {
        forget(brain, failure -> failure.isExpired(now));
    }

    private static List<TimedWantedItem> failures(Brain<Villager> brain) {
        return brain.getMemory(MemoryModuleTypes.COULD_NOT_FIND_ITEM.get()).orElse(List.of());
    }

    private static void forget(Brain<Villager> brain, Predicate<TimedWantedItem> remove) {
        List<TimedWantedItem> current = failures(brain);
        if (current.isEmpty()) {
            return;
        }
        List<TimedWantedItem> remaining = current.stream().filter(remove.negate()).toList();
        if (remaining.isEmpty()) {
            brain.eraseMemory(MemoryModuleTypes.COULD_NOT_FIND_ITEM.get());
        } else if (remaining.size() < current.size()) {
            brain.setMemoryWithExpiry(MemoryModuleTypes.COULD_NOT_FIND_ITEM.get(), remaining, COOLDOWN);
        }
    }
}
