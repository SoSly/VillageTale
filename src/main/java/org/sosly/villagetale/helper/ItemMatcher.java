package org.sosly.villagetale.helper;

import com.mojang.datafixers.util.Pair;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.data.WantedItem;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public enum ItemMatcher {
    PROFESSION_TOOL {
        @Override
        public List<IWantedItem> getFor(Villager villager) {
            return villager.getProfession().getTools();
        }
    },
    FOOD {
        @Override
        public List<IWantedItem> getFor(Villager villager) {
            return List.of(new WantedItem(ItemStack::isEdible, 3, 0));
        }
    },
    RESOURCES {
        @Override
        public List<IWantedItem> getFor(Villager villager) {
            if (!villager.getBrain().hasMemoryValue(MemoryModuleTypes.VILLAGE.get())) {
                return List.of();
            }

            if (!(villager.level() instanceof ServerLevel serverLevel)) {
                return List.of();
            }

            IVillageZone workplace = VillagesHelper.getWorkplaceZone(serverLevel, villager);
            if (workplace == null) {
                return List.of();
            }

            List<ItemStack> filter = workplace.getFilter();
            if (filter.isEmpty()) {
                List<IWantedItem> resources = villager.getProfession().getAlwaysWantedItems(villager);
                return resources.isEmpty() ? RECIPE_INGREDIENTS.getFor(villager) : resources;
            }

            return List.of(new WantedItem(stack -> {
                for (ItemStack wanted : filter) {
                    if (ItemStack.isSameItem(wanted, stack)) {
                        return true;
                    }
                }
                return false;
            }, 16, 0));
        }
    },
    RECIPE_INGREDIENTS {
        @Override
        public List<IWantedItem> getFor(Villager villager) {
            if (!(villager.level() instanceof ServerLevel level) || !villager.getBrain().hasMemoryValue(MemoryModuleTypes.CURRENT_RECIPE.get())) {
                return List.of();
            }

            Recipe<?> recipe = VillagerHelper.getCurrentRecipe(level, villager);
            if (recipe == null) {
                return List.of();
            }

            if (recipe instanceof SmithingTransformRecipe upgrade) {
                return smithingInputs(upgrade).stream()
                        .<IWantedItem>map(input -> new WantedItem(input, 1, 0))
                        .toList();
            }

            Map<String, Pair<Ingredient, Integer>> ingredientMap = new HashMap<>();

            for (Ingredient ingredient : recipe.getIngredients()) {
                if (ingredient.isEmpty()) {
                    continue;
                }

                ItemStack[] items = ingredient.getItems();
                if (items.length == 0) {
                    continue;
                }

                String key = Arrays.stream(items)
                        .map(stack -> stack.getItem().toString())
                        .sorted()
                        .collect(Collectors.joining(","));

                if (key.isEmpty()) {
                    continue;
                }

                if (ingredientMap.containsKey(key)) {
                    Pair<Ingredient, Integer> pair = ingredientMap.get(key);
                    ingredientMap.put(key, Pair.of(pair.getFirst(), pair.getSecond() + 1));
                } else {
                    ingredientMap.put(key, Pair.of(ingredient, 1));
                }
            }

            List<IWantedItem> wantedItems = new ArrayList<>();
            for (Pair<Ingredient, Integer> pair : ingredientMap.values()) {
                int neededCount = pair.getSecond();
                wantedItems.add(new WantedItem(pair.getFirst()::test, neededCount, neededCount - 1));
            }
            return wantedItems;
        }
    };

    public static ItemMatcher resourcesToKeep(Villager villager) {
        return villager.getBrain().hasMemoryValue(MemoryModuleTypes.CURRENT_RECIPE.get()) ? RECIPE_INGREDIENTS : RESOURCES;
    }

    public static List<Predicate<ItemStack>> smithingInputs(SmithingTransformRecipe recipe) {
        return List.of(recipe::isTemplateIngredient, recipe::isBaseIngredient, recipe::isAdditionIngredient);
    }

    public abstract List<IWantedItem> getFor(Villager villager);
}
