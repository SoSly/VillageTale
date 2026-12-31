package org.sosly.villagetale.profession.professions;

import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.SensorTypes;
import org.sosly.villagetale.entity.ai.behavior.CraftRecipeItem;
import org.sosly.villagetale.entity.ai.behavior.RefuelWorkstation;
import org.sosly.villagetale.entity.ai.behavior.TakeFromWorkstation;

public class Smelter extends AbstractProfession {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "smelter");

    public Smelter() {
        super(ID);
    }

    @Override
    public boolean supportsRecipeTeaching() {
        return true;
    }

    @Override
    public boolean canLearnRecipe(Recipe<?> recipe, RegistryAccess registries) {
        RecipeType<?> type = recipe.getType();
        return type == RecipeType.BLASTING || (type == RecipeType.SMELTING && !recipe.getResultItem(registries).has(DataComponents.FOOD));
    }

    @Override
    public ImmutableList<MemoryModuleType<?>> getMemoryModules() {
        return ImmutableList.of(
            MemoryModuleTypes.CURRENT_RECIPE.get(),
            MemoryModuleTypes.NEAREST_WORKSTATION.get(),
            MemoryModuleTypes.WORKSTATION_OUTPUT_READY.get(),
            MemoryModuleTypes.WORKSTATION_NEEDS_FUEL.get()
        );
    }

    @Override
    public ImmutableList<SensorType<? extends Sensor<? super Villager>>> getSensors() {
        return ImmutableList.of(
            SensorTypes.DOES_WORKSTATION_NEED_FUEL.get(),
            SensorTypes.HAS_FUEL.get(),
            SensorTypes.HAS_WORK_ZONE.get(),
            SensorTypes.HAS_WORKSTATION_OUTPUT.get(),
            SensorTypes.WHAT_SHOULD_BE_CRAFTED.get(),
            SensorTypes.WHERE_SHOULD_I_CRAFT.get()
        );
    }

    @Override
    public ImmutableList<? extends Pair<Integer, ? extends BehaviorControl<? super Villager>>> getWorkPackage(float speedModifier) {
        return ImmutableList.of(
            Pair.of(8, new RefuelWorkstation()),
            Pair.of(9, new TakeFromWorkstation()),
            Pair.of(10, new CraftRecipeItem())
        );
    }
}
