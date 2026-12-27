package org.sosly.villagetale.helper;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.entity.Villager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public class InventoryHelper {
    private static final int FOOD_TO_KEEP = 3;

    public static Map<ResourceLocation, Integer> limitDepositToSurplus(Villager villager, Map<ResourceLocation, Integer> requested) {
        if (ItemMatcher.resourcesToKeep(villager) != ItemMatcher.RECIPE_INGREDIENTS) {
            return requested;
        }

        Map<ResourceLocation, Integer> available = itemsToDeposit(villager);
        available.keySet().retainAll(requested.keySet());
        available.replaceAll((id, count) -> Math.min(count, requested.get(id)));
        return available;
    }

    public static Map<ResourceLocation, Integer> itemsToDeposit(Villager villager) {
        Map<ResourceLocation, Integer> counts = itemCounts(villager.getInventory());
        List<IWantedItem> tools = ItemMatcher.PROFESSION_TOOL.getFor(villager);
        ItemMatcher matcher = ItemMatcher.resourcesToKeep(villager);
        List<IWantedItem> resources = matcher.getFor(villager);
        boolean crafting = matcher == ItemMatcher.RECIPE_INGREDIENTS;
        Map<IWantedItem, Integer> reserved = new HashMap<>();
        Map<ResourceLocation, Integer> deposits = new HashMap<>();
        int foodNeeded = FOOD_TO_KEEP;
        for (var entry : counts.entrySet()) {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(entry.getKey()));
            int count = entry.getValue();
            int supplies = crafting ? 0 : resources.stream().filter(item -> item.getMatcher().test(stack))
                    .mapToInt(IWantedItem::getAmount).findFirst().orElse(0);
            int keep = crafting ? reserveIngredients(stack, count, resources, reserved) : supplies;
            if (supplies == 0 && tools.stream().anyMatch(tool -> tool.getMatcher().test(stack))) {
                continue;
            }
            if (supplies == 0 && stack.isEdible()) {
                int food = Math.min(count, foodNeeded);
                foodNeeded -= food;
                keep = Math.max(keep, food);
            }
            if (count > keep) {
                deposits.put(entry.getKey(), count - keep);
            }
        }
        return deposits;
    }

    private static int reserveIngredients(ItemStack stack, int count, List<IWantedItem> ingredients, Map<IWantedItem, Integer> reserved) {
        int keep = 0;
        for (IWantedItem ingredient : ingredients) {
            if (!ingredient.getMatcher().test(stack)) {
                continue;
            }
            int needed = ingredient.getAmount() - reserved.getOrDefault(ingredient, 0);
            int amount = Math.min(count - keep, needed);
            reserved.merge(ingredient, amount, Integer::sum);
            keep += amount;
            if (keep == count) {
                break;
            }
        }
        return keep;
    }

    private static Map<ResourceLocation, Integer> itemCounts(Container inventory) {
        Map<ResourceLocation, Integer> counts = new HashMap<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty()) {
                counts.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.getCount(), Integer::sum);
            }
        }
        return counts;
    }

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
