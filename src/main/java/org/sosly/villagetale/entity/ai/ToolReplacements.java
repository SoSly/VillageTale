package org.sosly.villagetale.entity.ai;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.ContainerHelper;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.zone.VillageStorage;

public final class ToolReplacements {
    public enum Status { READY, WAITING, MISSING }

    private ToolReplacements() {
    }

    public static void afterUse(ServerLevel level, Villager worker, ItemStack used) {
        if (!used.isEmpty() && !worn(used)) {
            return;
        }
        for (IWantedItem tool : worker.getProfession().getTools()) {
            if (check(level, worker, tool) == Status.MISSING && !worker.getBrain().hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get())) {
                StorageSearch.request(worker.getBrain(), tool, level.getGameTime());
            }
        }
    }

    public static Status check(ServerLevel level, Villager worker, IWantedItem tool) {
        ItemStack current = ItemStack.EMPTY;
        var inventory = worker.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty() || !tool.getMatcher().test(stack)) {
                continue;
            }
            if (!current.isEmpty() || !worn(stack)) {
                return Status.READY;
            }
            current = stack;
        }
        IVillageCapability village = worker.getVillage().map(id -> VillagesHelper.getVillageCapability(level, id)).orElse(null);
        if (current.isEmpty()) {
            return village != null && village.getRequisitions().waitForDelivery(worker, tool) ? Status.WAITING : Status.MISSING;
        }
        if (village != null) {
            requestReplacement(level, village, worker, tool, current);
        }
        return Status.READY;
    }

    private static void requestReplacement(ServerLevel level, IVillageCapability village, Villager worker, IWantedItem tool, ItemStack current) {
        var orders = village.getRequisitions();
        var existing = orders.replacement(worker.getUUID(), tool);
        if (existing != null && existing.porter() != null) {
            return;
        }
        var workplace = village.getStorage().workplace(worker.getUUID());
        if (workplace == null) {
            return;
        }
        var containers = VillageStorage.containers(level, workplace);
        if (containers.isEmpty() || containers.stream().anyMatch(pos -> ContainerHelper.hasMatchingItem(level, pos, tool.getMatcher()))) {
            if (existing != null) {
                orders.remove(existing);
            }
            return;
        }
        if (existing == null) {
            orders.requestTool(workplace.getUUID(), worker.getUUID(), tool, current);
        }
    }

    private static boolean worn(ItemStack stack) {
        return stack.isDamageableItem() && (stack.getMaxDamage() - stack.getDamageValue()) * 100L
                <= (long) stack.getMaxDamage() * CommonConfig.toolReplacementPercent;
    }
}
