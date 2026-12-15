package org.sosly.villagetale.helper;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.entity.Villager;

import java.util.List;
import java.util.function.Predicate;

public class InventoryHelper {

    public static ItemStack getItem(Villager villager, Predicate<ItemStack> matcher) {
        Container inventory = villager.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (matcher.test(stack)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    public static ItemStack getItem(Villager villager, Predicate<ItemStack> matcher, IVillageZone zone) {
        if (zone == null) {
            return getItem(villager, matcher);
        }

        List<ItemStack> wantedItems = zone.getFilter();
        if (wantedItems.isEmpty()) {
            return getItem(villager, matcher);
        }

        Container inventory = villager.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!matcher.test(stack)) {
                continue;
            }

            for (ItemStack wanted : wantedItems) {
                if (ItemStack.isSameItem(wanted, stack)) {
                    return stack;
                }
            }
        }

        return ItemStack.EMPTY;
    }
}
