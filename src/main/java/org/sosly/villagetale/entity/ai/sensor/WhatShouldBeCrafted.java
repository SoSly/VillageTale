package org.sosly.villagetale.entity.ai.sensor;

import java.util.Set;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.NotNull;
import org.sosly.villagetale.data.Production.Demand;
import org.sosly.villagetale.data.Production;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.CraftingOrder;
import org.sosly.villagetale.entity.ai.StorageRoute;

public class WhatShouldBeCrafted extends VillagerSensor {
    public WhatShouldBeCrafted() {
        super("what_should_be_crafted");
    }

    @Override
    protected void doTick(@NotNull ServerLevel level, @NotNull Villager villager) {
        var brain = villager.getBrain();
        if (!brain.isActive(Activity.WORK) || !brain.hasMemoryValue(MemoryModuleTypes.WORK_ZONE.get())) {
            CraftingOrder.cancel(villager);
            return;
        }

        long now = level.getGameTime();
        CraftingOrder current = CraftingOrder.current(villager);
        if (current != null) {
            if (!current.authorized(villager, now) || !current.stillAssigned(level, villager) || current.blocked(villager, now)) {
                CraftingOrder.cancel(villager);
            }
            return;
        }

        var village = StorageRoute.village(level, villager);
        if (village == null) {
            return;
        }
        CraftingOrder selected = select(level, villager, village.getProduction(), now);
        if (selected == null || !selected.claim(villager, now)) {
            observe(level, villager, "nothing");
            return;
        }
        observeNamed(level, villager, "ready", selected.recipe().getResultItem(level.registryAccess()).getDescriptionId());
    }

    private CraftingOrder select(ServerLevel level, Villager villager, Production production, long now) {
        var known = villager.getRecipeKnowledge().known();
        CraftingOrder fallback = null;
        for (ResourceLocation id : Util.toShuffledList(known.stream(), level.getRandom())) {
            RecipeHolder<?> recipe = level.getRecipeManager().byKey(id).orElse(null);
            if (recipe == null) {
                continue;
            }
            ItemStack result = recipe.value().getResultItem(level.registryAccess());
            if (result.isEmpty()) {
                continue;
            }
            Demand demand = production.demand(BuiltInRegistries.ITEM.getKey(result.getItem()), now);
            if (demand == Demand.SATISFIED || (demand == Demand.UNLIMITED && fallback != null)) {
                continue;
            }
            CraftingOrder order = new CraftingOrder(production, recipe, result);
            if (order.blocked(villager, now)) {
                continue;
            }
            if (demand == Demand.NEEDED || production.targets().isEmpty()) {
                return order;
            }
            fallback = order;
        }
        return fallback;
    }

    @Override
    public @NotNull Set<MemoryModuleType<?>> requires() {
        return Set.of(MemoryModuleTypes.CURRENT_RECIPE.get(), MemoryModuleTypes.VILLAGE.get(),
                MemoryModuleTypes.WORK_ZONE.get(), MemoryModuleTypes.COULD_NOT_FIND_ITEM.get());
    }
}
