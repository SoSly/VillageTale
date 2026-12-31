package org.sosly.villagetale.helper;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.data.WantedItem;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.CraftingOrder;
import org.sosly.villagetale.zone.type.Farmland;
import org.sosly.villagetale.zone.type.Forest;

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
            return List.of(new WantedItem("villagetale:food", stack -> stack.has(DataComponents.FOOD), 3, 0, "villagetale.wanted.food"));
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

            return List.of(new WantedItem(WantedItem.itemsKey(filter.stream()), stack -> {
                for (ItemStack wanted : filter) {
                    if (ItemStack.isSameItem(wanted, stack)) {
                        return true;
                    }
                }
                return false;
            }, 16, 0, filterDescription(workplace, filter)));
        }

        private String filterDescription(IVillageZone workplace, List<ItemStack> filter) {
            if (filter.size() == 1) {
                return filter.get(0).getDescriptionId();
            }
            if (workplace.getType() instanceof Farmland) {
                return "villagetale.wanted.crops";
            }
            if (workplace.getType() instanceof Forest) {
                return "villagetale.wanted.saplings";
            }
            return "villagetale.wanted.filtered";
        }
    },
    RECIPE_INGREDIENTS {
        @Override
        public List<IWantedItem> getFor(Villager villager) {
            CraftingOrder order = CraftingOrder.current(villager);
            return order == null ? List.of() : order.ingredients();
        }
    };

    public static List<IWantedItem> ingredients(RecipeHolder<?> holder) {
        Recipe<?> recipe = holder.value();
        if (recipe instanceof SmithingTransformRecipe upgrade) {
            List<String> smithingDescriptions = List.of("villagetale.wanted.template",
                    "villagetale.wanted.base", "villagetale.wanted.addition");
            List<Predicate<ItemStack>> inputs = smithingInputs(upgrade);
            List<IWantedItem> wanted = new ArrayList<>();
            for (int i = 0; i < inputs.size(); i++) {
                String key = "villagetale:smithing/" + holder.id() + "/" + i;
                wanted.add(new WantedItem(key, inputs.get(i), 1, 0, smithingDescriptions.get(i)));
            }
            return wanted;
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

            String key = IngredientSupport.simple(ingredient) ? WantedItem.itemsKey(Arrays.stream(items))
                    : "villagetale:ingredient/" + Ingredient.CODEC.encodeStart(JsonOps.INSTANCE, ingredient).getOrThrow();

            if (ingredientMap.containsKey(key)) {
                Pair<Ingredient, Integer> pair = ingredientMap.get(key);
                ingredientMap.put(key, Pair.of(pair.getFirst(), pair.getSecond() + 1));
            } else {
                ingredientMap.put(key, Pair.of(ingredient, 1));
            }
        }

        List<IWantedItem> wantedItems = new ArrayList<>();
        for (var entry : ingredientMap.entrySet()) {
            Pair<Ingredient, Integer> pair = entry.getValue();
            int neededCount = pair.getSecond();
            ItemStack[] choices = pair.getFirst().getItems();
            String name = choices.length == 1 ? choices[0].getDescriptionId() : "villagetale.wanted.ingredient";
            wantedItems.add(new WantedItem(entry.getKey(), pair.getFirst()::test, neededCount, neededCount - 1, name));
        }
        return wantedItems;
    }

    public static ItemMatcher resourcesToKeep(Villager villager) {
        return villager.getBrain().hasMemoryValue(MemoryModuleTypes.CURRENT_RECIPE.get()) ? RECIPE_INGREDIENTS : RESOURCES;
    }

    public static List<Predicate<ItemStack>> smithingInputs(SmithingTransformRecipe recipe) {
        return List.of(recipe::isTemplateIngredient, recipe::isBaseIngredient, recipe::isAdditionIngredient);
    }

    public abstract List<IWantedItem> getFor(Villager villager);
}
