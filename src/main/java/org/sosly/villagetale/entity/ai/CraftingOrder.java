package org.sosly.villagetale.entity.ai;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.sosly.villagetale.api.IWantedItem;
import org.sosly.villagetale.data.Production;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.ItemMatcher;

public final class CraftingOrder {
    private final Production production;
    private final RecipeHolder<?> recipe;
    private final ResourceLocation output;
    private final int amount;
    private final List<IWantedItem> ingredients;
    private long expiresAt;

    public CraftingOrder(Production production, RecipeHolder<?> recipe, ItemStack result) {
        this.production = production;
        this.recipe = recipe;
        this.output = BuiltInRegistries.ITEM.getKey(result.getItem());
        this.amount = result.getCount();
        this.ingredients = List.copyOf(ItemMatcher.ingredients(recipe));
    }

    public static CraftingOrder current(Villager villager) {
        var brain = villager.getBrain();
        if (!brain.hasMemoryValue(MemoryModuleTypes.CURRENT_RECIPE.get())) {
            return null;
        }
        return brain.getMemory(MemoryModuleTypes.CURRENT_RECIPE.get()).orElseThrow();
    }

    public Recipe<?> recipe() {
        return recipe.value();
    }

    public ResourceLocation recipeId() {
        return recipe.id();
    }

    public List<IWantedItem> ingredients() {
        return ingredients;
    }

    public boolean blocked(Villager villager, long now) {
        for (IWantedItem ingredient : ingredients) {
            if (StorageSearch.isOnCooldown(villager.getBrain(), ingredient, now) && StorageSearch.remaining(villager, ingredient) > 0) {
                return true;
            }
        }
        return false;
    }

    public boolean claim(Villager villager, long now) {
        if (!production.claim(output, villager.getUUID(), amount, now)) {
            return false;
        }
        expiresAt = now + Production.CLAIM_DURATION;
        villager.getBrain().setMemory(MemoryModuleTypes.CURRENT_RECIPE.get(), this);
        return true;
    }

    public boolean authorized(Villager villager, long now) {
        return now < expiresAt && villager.getBrain().isActive(Activity.WORK)
                && villager.getBrain().hasMemoryValue(MemoryModuleTypes.WORK_ZONE.get())
                && production.authorizes(output, villager.getUUID(), now);
    }

    public boolean stillAssigned(ServerLevel level, Villager villager) {
        var village = StorageRoute.village(level, villager);
        return village != null && village.getProduction() == production
                && villager.getRecipeKnowledge().knows(level, recipe.id())
                && level.getRecipeManager().byKey(recipe.id()).orElse(null) == recipe;
    }

    public boolean renew(Villager villager, long now) {
        production.release(output, villager.getUUID());
        return claim(villager, now);
    }

    public static void cancel(Villager villager) {
        CraftingOrder order = current(villager);
        if (order == null) {
            return;
        }
        order.production.release(order.output, villager.getUUID());
        var brain = villager.getBrain();
        brain.eraseMemory(MemoryModuleTypes.CURRENT_RECIPE.get());
        brain.eraseMemory(MemoryModuleTypes.NEAREST_WORKSTATION.get());
        IWantedItem wanted = brain.getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElse(null);
        if (wanted != null && order.ingredients.contains(wanted)) {
            brain.eraseMemory(MemoryModuleTypes.WANTED_ITEM.get());
            brain.eraseMemory(MemoryModuleTypes.FOUND_ITEM.get());
            brain.eraseMemory(MemoryModuleTypes.ALREADY_SCANNED_STORAGES.get());
        }
    }
}
