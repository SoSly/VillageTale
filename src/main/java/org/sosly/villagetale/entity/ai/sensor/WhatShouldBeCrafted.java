package org.sosly.villagetale.entity.ai.sensor;

import com.google.common.collect.ImmutableSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.crafting.Recipe;
import org.jetbrains.annotations.NotNull;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.VillagerHelper;

public class WhatShouldBeCrafted extends VillagerSensor {
    public WhatShouldBeCrafted() {
        super("what_should_be_crafted");
    }

    @Override
    protected void doTick(@NotNull ServerLevel level, @NotNull Villager villager) {
        if (villager.getBrain().hasMemoryValue(MemoryModuleTypes.CURRENT_RECIPE.get())) {
            return;
        }

        Optional<ResourceLocation> recipe = VillagerHelper.getRandomRecipe(level, villager);
        if (recipe.isEmpty()) {
            observe(level, villager, "nothing");
            return;
        }

        Recipe<?> selected = level.getRecipeManager().byKey(recipe.get()).orElse(null);
        if (selected == null) {
            return;
        }

        villager.getBrain().setMemoryWithExpiry(MemoryModuleTypes.CURRENT_RECIPE.get(), recipe.get(), 2400L);
        observeNamed(level, villager, "ready", selected.getResultItem(level.registryAccess()).getDescriptionId());
    }

    @Override
    public @NotNull Set<MemoryModuleType<?>> requires() {
        return ImmutableSet.of(
            MemoryModuleTypes.CURRENT_RECIPE.get()
        );
    }
}
