package org.sosly.villagetale.menu;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.sosly.villagetale.api.IProfession;
import org.sosly.villagetale.data.RecipeManager;

public record LessonStation(RecipeType<?> type, Block block) {
    static List<LessonStation> available(ServerLevel level, IProfession profession) {
        if (!profession.supportsRecipeTeaching()) {
            return List.of();
        }
        Map<RecipeType<?>, LessonStation> stations = new LinkedHashMap<>();
        for (Recipe<?> recipe : level.getRecipeManager().getRecipes()) {
            if (stations.containsKey(recipe.getType()) || !supported(recipe.getType()) || !allowed(level, profession, recipe)) {
                continue;
            }
            RecipeManager.getInstance().getCraftingBlock(recipe).filter(block -> block != Blocks.AIR)
                    .ifPresent(block -> stations.put(recipe.getType(), new LessonStation(recipe.getType(), block)));
        }
        return List.copyOf(stations.values());
    }

    private static boolean supported(RecipeType<?> type) {
        return type == RecipeType.CRAFTING || type == RecipeType.SMITHING || type == RecipeType.STONECUTTING
                || type == RecipeType.SMELTING || type == RecipeType.BLASTING || type == RecipeType.SMOKING || type == RecipeType.CAMPFIRE_COOKING;
    }

    private static boolean allowed(ServerLevel level, IProfession profession, Recipe<?> recipe) {
        return !recipe.getResultItem(level.registryAccess()).isEmpty() && !recipe.isIncomplete()
                && profession.canLearnRecipe(recipe, level.registryAccess());
    }

    boolean accepts(ServerLevel level, IProfession profession, Recipe<?> recipe) {
        return type == recipe.getType() && profession.supportsRecipeTeaching() && allowed(level, profession, recipe)
                && RecipeManager.getInstance().getCraftingBlock(recipe).filter(block::equals).isPresent();
    }

    public List<Recipe<?>> matches(Level level, CraftingContainer inputs) {
        if (inputs.isEmpty()) {
            return List.of();
        }
        var recipes = level.getRecipeManager();
        List<Recipe<?>> matches = new ArrayList<>();
        if (type == RecipeType.CRAFTING) {
            matches.addAll(recipes.getRecipesFor(RecipeType.CRAFTING, inputs, level));
        } else if (type == RecipeType.SMITHING) {
            matches.addAll(recipes.getRecipesFor(RecipeType.SMITHING, inputs, level));
        } else if (type == RecipeType.STONECUTTING) {
            matches.addAll(recipes.getRecipesFor(RecipeType.STONECUTTING, inputs, level));
        } else if (type == RecipeType.SMELTING) {
            matches.addAll(recipes.getRecipesFor(RecipeType.SMELTING, inputs, level));
        } else if (type == RecipeType.BLASTING) {
            matches.addAll(recipes.getRecipesFor(RecipeType.BLASTING, inputs, level));
        } else if (type == RecipeType.SMOKING) {
            matches.addAll(recipes.getRecipesFor(RecipeType.SMOKING, inputs, level));
        } else if (type == RecipeType.CAMPFIRE_COOKING) {
            matches.addAll(recipes.getRecipesFor(RecipeType.CAMPFIRE_COOKING, inputs, level));
        }
        matches.removeIf(recipe -> recipe.getResultItem(level.registryAccess()).isEmpty());
        return matches;
    }

    void write(FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(BuiltInRegistries.RECIPE_TYPE.getKey(type));
        buffer.writeResourceLocation(BuiltInRegistries.BLOCK.getKey(block));
    }

    static LessonStation read(FriendlyByteBuf buffer) {
        ResourceLocation type = buffer.readResourceLocation();
        return new LessonStation(BuiltInRegistries.RECIPE_TYPE.get(type), BuiltInRegistries.BLOCK.get(buffer.readResourceLocation()));
    }
}
