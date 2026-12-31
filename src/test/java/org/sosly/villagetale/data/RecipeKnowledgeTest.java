package org.sosly.villagetale.data;

import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.config.CommonConfig;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RecipeKnowledgeTest {
    private RecipeKnowledge knowledge;
    private VillagerStats stats;
    private int originalMultiplier;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void setUp() {
        originalMultiplier = CommonConfig.recipeCapacityMultiplier;
        stats = new VillagerStats();
        knowledge = new RecipeKnowledge(stats);
    }

    @AfterEach
    void restoreMultiplier() {
        CommonConfig.recipeCapacityMultiplier = originalMultiplier;
    }

    @Test
    void testCapacityUsesCurrentIntellectAndMultiplier() {
        stats.setIntellect(4);
        assertEquals(4L, knowledge.getRecipeCapacity());

        CommonConfig.recipeCapacityMultiplier = 3;
        assertEquals(12L, knowledge.getRecipeCapacity());

        stats.setIntellect(20);
        CommonConfig.recipeCapacityMultiplier = Integer.MAX_VALUE;
        assertEquals(20L * Integer.MAX_VALUE, knowledge.getRecipeCapacity());
    }

    @Test
    void testLearningAtCapacityAndAfterForgetting() {
        ResourceLocation first = ResourceLocation.withDefaultNamespace("iron_sword");
        ResourceLocation second = ResourceLocation.withDefaultNamespace("diamond_pickaxe");
        ServerLevel level = mock(ServerLevel.class);
        RecipeManager manager = mock(RecipeManager.class);
        Recipe<?> recipe = mock(Recipe.class);
        CommonConfig.recipeCapacityMultiplier = 1;
        when(level.getRecipeManager()).thenReturn(manager);
        doReturn(Optional.of(new RecipeHolder<>(first, recipe))).when(manager).byKey(first);
        doReturn(Optional.of(new RecipeHolder<>(second, recipe))).when(manager).byKey(second);

        assertTrue(knowledge.learn(level, first));
        assertFalse(knowledge.learn(level, second));
        assertTrue(knowledge.forget(first));
        assertTrue(knowledge.learn(level, second));
    }

    @Test
    void testLoweringCapacityPrunesOnlyTheExcess() {
        List<ResourceLocation> recipes = List.of(
            ResourceLocation.withDefaultNamespace("iron_sword"),
            ResourceLocation.withDefaultNamespace("diamond_pickaxe"),
            ResourceLocation.fromNamespaceAndPath("villagetale", "custom_recipe")
        );
        CompoundTag tag = new CompoundTag();
        ListTag recipeList = new ListTag();
        recipes.forEach(recipe -> recipeList.add(StringTag.valueOf(recipe.toString())));
        tag.put("recipes", recipeList);
        knowledge.deserializeInto(tag);

        CommonConfig.recipeCapacityMultiplier = 3;
        RandomSource random = RandomSource.create(173L);
        knowledge.pruneToCapacity(random);
        assertEquals(3, knowledge.known().size());

        CommonConfig.recipeCapacityMultiplier = 2;
        knowledge.pruneToCapacity(random);
        assertEquals(2, knowledge.known().size());
        assertTrue(recipes.containsAll(knowledge.known()));

        RecipeKnowledge reloaded = RecipeKnowledge.deserializeNBT(knowledge.serializeNBT(), stats);
        reloaded.pruneToCapacity(random);
        assertEquals(knowledge.known(), reloaded.known());
    }

    @Test
    void forgettingAllRecipesRestoresCapacityAndPersists() {
        stats.setIntellect(2);
        CommonConfig.recipeCapacityMultiplier = 1;
        ServerLevel level = mock(ServerLevel.class);
        RecipeManager manager = mock(RecipeManager.class);
        when(level.getRecipeManager()).thenReturn(manager);
        ResourceLocation bread = ResourceLocation.withDefaultNamespace("bread");
        ResourceLocation cake = ResourceLocation.withDefaultNamespace("cake");
        doReturn(Optional.of(new RecipeHolder<>(bread, mock(Recipe.class)))).when(manager).byKey(bread);
        doReturn(Optional.of(new RecipeHolder<>(cake, mock(Recipe.class)))).when(manager).byKey(cake);
        assertTrue(knowledge.learn(level, bread));
        assertTrue(knowledge.learn(level, cake));

        knowledge.forgetAll();

        assertTrue(knowledge.known().isEmpty());
        RecipeKnowledge reloaded = RecipeKnowledge.deserializeNBT(knowledge.serializeNBT(), stats);
        assertTrue(reloaded.known().isEmpty());
        assertTrue(reloaded.learn(level, bread));
        assertTrue(reloaded.learn(level, cake));
    }

    @Test
    void testKnownReturnsEmptySetInitially() {
        assertTrue(knowledge.known().isEmpty());
    }

    @Test
    void testForgetRemovesRecipe() {
        knowledge.forget(ResourceLocation.withDefaultNamespace("iron_sword"));

        assertTrue(knowledge.known().isEmpty());
    }

    @Test
    void testSerializeEmptyKnowledge() {
        CompoundTag tag = knowledge.serializeNBT();

        assertTrue(tag.contains("recipes"));
        ListTag recipeList = tag.getList("recipes", Tag.TAG_STRING);
        assertEquals(0, recipeList.size());
    }

    @Test
    void testDeserializeEmptyTag() {
        CompoundTag tag = new CompoundTag();

        knowledge.deserializeInto(tag);

        assertTrue(knowledge.known().isEmpty());
    }

    @Test
    void testDeserializeEmptyRecipeList() {
        CompoundTag tag = new CompoundTag();
        tag.put("recipes", new ListTag());

        knowledge.deserializeInto(tag);

        assertTrue(knowledge.known().isEmpty());
    }

    @Test
    void testSerializeAndDeserializeSingleRecipe() {
        CompoundTag tag = new CompoundTag();
        ListTag recipeList = new ListTag();
        recipeList.add(StringTag.valueOf("minecraft:iron_sword"));
        tag.put("recipes", recipeList);

        knowledge.deserializeInto(tag);

        assertEquals(1, knowledge.known().size());
        assertTrue(knowledge.known().contains(ResourceLocation.withDefaultNamespace("iron_sword")));
    }

    @Test
    void testSerializeAndDeserializeMultipleRecipes() {
        CompoundTag tag = new CompoundTag();
        ListTag recipeList = new ListTag();
        recipeList.add(StringTag.valueOf("minecraft:iron_sword"));
        recipeList.add(StringTag.valueOf("minecraft:diamond_pickaxe"));
        recipeList.add(StringTag.valueOf("villagetale:custom_recipe"));
        tag.put("recipes", recipeList);

        knowledge.deserializeInto(tag);

        assertEquals(3, knowledge.known().size());
        assertTrue(knowledge.known().contains(ResourceLocation.withDefaultNamespace("iron_sword")));
        assertTrue(knowledge.known().contains(ResourceLocation.withDefaultNamespace("diamond_pickaxe")));
        assertTrue(knowledge.known().contains(ResourceLocation.fromNamespaceAndPath("villagetale", "custom_recipe")));
    }

    @Test
    void testSerializeAfterDeserialize() {
        CompoundTag inputTag = new CompoundTag();
        ListTag inputRecipeList = new ListTag();
        inputRecipeList.add(StringTag.valueOf("minecraft:iron_sword"));
        inputRecipeList.add(StringTag.valueOf("minecraft:diamond_pickaxe"));
        inputTag.put("recipes", inputRecipeList);

        knowledge.deserializeInto(inputTag);
        CompoundTag outputTag = knowledge.serializeNBT();

        ListTag outputRecipeList = outputTag.getList("recipes", Tag.TAG_STRING);
        assertEquals(2, outputRecipeList.size());

        boolean hasIronSword = false;
        boolean hasDiamondPickaxe = false;
        for (Tag tag : outputRecipeList) {
            String recipe = tag.getAsString();
            if (recipe.equals("minecraft:iron_sword")) {
                hasIronSword = true;
            }
            if (recipe.equals("minecraft:diamond_pickaxe")) {
                hasDiamondPickaxe = true;
            }
        }

        assertTrue(hasIronSword);
        assertTrue(hasDiamondPickaxe);
    }

    @Test
    void testDeserializeNBTStaticMethod() {
        CompoundTag tag = new CompoundTag();
        ListTag recipeList = new ListTag();
        recipeList.add(StringTag.valueOf("minecraft:iron_sword"));
        recipeList.add(StringTag.valueOf("minecraft:diamond_pickaxe"));
        tag.put("recipes", recipeList);

        RecipeKnowledge deserialized = RecipeKnowledge.deserializeNBT(tag, stats);

        assertEquals(2, deserialized.known().size());
        assertTrue(deserialized.known().contains(ResourceLocation.withDefaultNamespace("iron_sword")));
        assertTrue(deserialized.known().contains(ResourceLocation.withDefaultNamespace("diamond_pickaxe")));
    }

    @Test
    void testForgetRecipeAfterDeserialization() {
        CompoundTag tag = new CompoundTag();
        ListTag recipeList = new ListTag();
        recipeList.add(StringTag.valueOf("minecraft:iron_sword"));
        recipeList.add(StringTag.valueOf("minecraft:diamond_pickaxe"));
        tag.put("recipes", recipeList);

        knowledge.deserializeInto(tag);
        boolean removed = knowledge.forget(ResourceLocation.withDefaultNamespace("iron_sword"));

        assertTrue(removed);
        assertEquals(1, knowledge.known().size());
        assertFalse(knowledge.known().contains(ResourceLocation.withDefaultNamespace("iron_sword")));
        assertTrue(knowledge.known().contains(ResourceLocation.withDefaultNamespace("diamond_pickaxe")));
    }

    @Test
    void testForgetNonExistentRecipe() {
        CompoundTag tag = new CompoundTag();
        ListTag recipeList = new ListTag();
        recipeList.add(StringTag.valueOf("minecraft:iron_sword"));
        tag.put("recipes", recipeList);

        knowledge.deserializeInto(tag);
        boolean removed = knowledge.forget(ResourceLocation.withDefaultNamespace("diamond_pickaxe"));

        assertFalse(removed);
        assertEquals(1, knowledge.known().size());
    }
}
