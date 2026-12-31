package org.sosly.villagetale.data;

import com.google.common.collect.ImmutableSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.sosly.villagetale.api.IRecipeKnowledge;
import org.sosly.villagetale.config.CommonConfig;

public class RecipeKnowledge implements IRecipeKnowledge {
    private final Set<ResourceLocation> recipes = new HashSet<>();
    private final VillagerStats stats;

    public RecipeKnowledge(VillagerStats stats) {
        this.stats = stats;
    }

    public long getRecipeCapacity() {
        return (long) stats.getIntellect() * CommonConfig.recipeCapacityMultiplier;
    }

    public void pruneToCapacity(RandomSource random) {
        long capacity = getRecipeCapacity();
        if (recipes.size() <= capacity) {
            return;
        }

        int excess = recipes.size() - (int) capacity;
        List<ResourceLocation> shuffled = Util.toShuffledList(recipes.stream(), random);
        recipes.removeAll(shuffled.subList(0, excess));
    }

    @Override
    public ImmutableSet<ResourceLocation> known() {
        return ImmutableSet.copyOf(recipes);
    }

    @Override
    public boolean knows(ServerLevel level, ResourceLocation recipeId) {
        Optional<? extends Recipe<?>> recipe = getRecipe(level, recipeId);
        if (recipe.isEmpty()) {
            recipes.remove(recipeId);
            return false;
        }

        return recipes.contains(recipeId);
    }

    @Override
    public boolean learn(ServerLevel level, ResourceLocation recipeId) {
        if (recipes.size() >= getRecipeCapacity() || getRecipe(level, recipeId).isEmpty()) {
            return false;
        }

        return recipes.add(recipeId);
    }

    @Override
    public boolean forget(ResourceLocation recipeId) {
        return recipes.remove(recipeId);
    }

    public void forgetAll() {
        recipes.clear();
    }

    private Optional<? extends Recipe<?>> getRecipe(ServerLevel level, ResourceLocation recipeId) {
        RecipeManager recipeManager = level.getRecipeManager();
        return recipeManager.byKey(recipeId).map(RecipeHolder::value);
    }

    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();

        ListTag recipeList = new ListTag();
        for (ResourceLocation recipe : recipes) {
            recipeList.add(StringTag.valueOf(recipe.toString()));
        }
        tag.put("recipes", recipeList);

        return tag;
    }

    public void deserializeInto(CompoundTag nbt) {
        if (!nbt.contains("recipes", Tag.TAG_LIST)) {
            return;
        }

        ListTag recipeList = nbt.getList("recipes", Tag.TAG_STRING);
        for (Tag tag : recipeList) {
            recipes.add(ResourceLocation.parse(tag.getAsString()));
        }
    }

    public static RecipeKnowledge deserializeNBT(CompoundTag nbt, VillagerStats stats) {
        RecipeKnowledge knowledge = new RecipeKnowledge(stats);
        knowledge.deserializeInto(nbt);
        return knowledge;
    }
}
