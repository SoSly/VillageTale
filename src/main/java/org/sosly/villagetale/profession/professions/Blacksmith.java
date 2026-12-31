package org.sosly.villagetale.profession.professions;

import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.util.Pair;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.SensorTypes;
import org.sosly.villagetale.entity.ai.behavior.CraftRecipeItem;

public class Blacksmith extends AbstractProfession {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "blacksmith");

    public Blacksmith() {
        super(ID);
    }

    @Override
    public boolean canLearnRecipe(Recipe<?> recipe, RegistryAccess registries) {
        if (recipe.getType() != RecipeType.CRAFTING && !(recipe instanceof SmithingTransformRecipe)) {
            return false;
        }
        return getLearnableItems().matches(recipe.getResultItem(registries));
    }

    @Override
    public Predicate<BlockState> getWorkstationFilter(Recipe<?> recipe) {
        if (recipe instanceof SmithingTransformRecipe) {
            return state -> state.is(Blocks.SMITHING_TABLE);
        }
        return state -> state.is(BlockTags.ANVIL);
    }

    @Override
    public boolean shouldAnimateCrafting(int elapsedTicks, int totalTicks, int ingredientCount) {
        int ticksPerAction = totalTicks / (ingredientCount + 1);
        return elapsedTicks < totalTicks && elapsedTicks % ticksPerAction == 0;
    }

    @Override
    public Optional<ResourceLocation> getCraftingSound(Recipe<?> recipe) {
        return Optional.of(SoundEvents.ANVIL_USE.getLocation());
    }

    @Override
    public ImmutableList<MemoryModuleType<?>> getMemoryModules() {
        return ImmutableList.of(
            MemoryModuleTypes.CURRENT_RECIPE.get(),
            MemoryModuleTypes.NEAREST_WORKSTATION.get()
        );
    }

    @Override
    public ImmutableList<SensorType<? extends Sensor<? super Villager>>> getSensors() {
        return ImmutableList.of(
            SensorTypes.HAS_WORK_ZONE.get(),
            SensorTypes.WHAT_SHOULD_BE_CRAFTED.get(),
            SensorTypes.WHERE_SHOULD_I_CRAFT.get()
        );
    }

    @Override
    public ImmutableList<? extends Pair<Integer, ? extends BehaviorControl<? super Villager>>> getWorkPackage(float speedModifier) {
        return ImmutableList.of(Pair.of(10, new CraftRecipeItem()));
    }
}
