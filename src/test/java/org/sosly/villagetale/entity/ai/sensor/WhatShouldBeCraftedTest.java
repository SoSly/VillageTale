package org.sosly.villagetale.entity.ai.sensor;

import com.google.common.collect.ImmutableSet;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.sosly.villagetale.data.Production.Demand;
import org.sosly.villagetale.data.RecipeKnowledge;
import org.sosly.villagetale.data.VillagerActivity;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.ai.CraftingOrder;
import org.sosly.villagetale.entity.ai.CraftingTest;
import org.sosly.villagetale.entity.ai.StorageSearch;
import org.sosly.villagetale.event.VillagerActivityEvent;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.profession.professions.Carpenter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class WhatShouldBeCraftedTest extends CraftingTest {
    private static final ResourceLocation STICK = ResourceLocation.withDefaultNamespace("stick");
    private static final ResourceLocation BOWL = ResourceLocation.withDefaultNamespace("bowl");
    private final RecipeManager recipes = mock(RecipeManager.class);
    private final RecipeKnowledge knowledge = mock(RecipeKnowledge.class);
    private final WhatShouldBeCrafted sensor = new WhatShouldBeCrafted();
    private MockedStatic<VillagesHelper> villages;
    private ResourceLocation sticks;
    private ResourceLocation bowls;

    @BeforeEach
    void setUp() {
        villages = mockStatic(VillagesHelper.class);
        villages.when(() -> VillagesHelper.getVillageCapability(level, villageId)).thenReturn(village);
        villages.when(() -> VillagesHelper.getWorkplaceZone(level, villager)).thenReturn(workplace);
        when(level.getRecipeManager()).thenReturn(recipes);
        when(level.getRandom()).thenReturn(RandomSource.create(42));
        when(villager.getRecipeKnowledge()).thenReturn(knowledge);
        when(villager.getProfession()).thenReturn(new Carpenter());
        when(villager.blockPosition()).thenReturn(BlockPos.ZERO);
        when(inventory.getContainerSize()).thenReturn(1);
        when(inventory.getItem(0)).thenReturn(ItemStack.EMPTY);
        Ingredient plank = Ingredient.of(Items.OAK_PLANKS);
        sticks = recipe("sticks", new ItemStack(Items.STICK, 4), plank, plank);
        bowls = recipe("bowls", new ItemStack(Items.BOWL, 4), Ingredient.of(Items.BIRCH_PLANKS));
        when(knowledge.known()).thenReturn(ImmutableSet.of(sticks, bowls));
    }

    @AfterEach
    void tearDown() {
        villages.close();
    }

    private ResourceLocation recipe(String name, ItemStack output, Ingredient... inputs) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("test", name);
        Recipe<?> recipe = mock(Recipe.class);
        when(recipe.getIngredients()).thenReturn(NonNullList.of(Ingredient.EMPTY, inputs));
        when(recipe.getResultItem(null)).thenReturn(output);
        doReturn(Optional.of(new RecipeHolder<>(id, recipe))).when(recipes).byKey(id);
        when(knowledge.knows(level, id)).thenReturn(true);
        return id;
    }

    private ResourceLocation select() {
        sensor.doTick(level, villager);
        CraftingOrder order = CraftingOrder.current(villager);
        return order == null ? null : order.recipeId();
    }

    @Test
    void reservesFullBatchBeforeGatheringAndHonorsAChangedTarget() {
        production.add(Map.of(STICK, 4));
        assertEquals(sticks, select());
        assertEquals(Demand.SATISFIED, production.demand(STICK, 0));
        assertTrue(production.hasClaim(STICK, villagerId, 0));
        assertFalse(brain.hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get()));
        production.edit(STICK, 0);
        assertEquals(sticks, select());
        CraftingOrder.cancel(villager);
        assertEquals(bowls, select());
        assertFalse(production.hasClaim(BOWL, villagerId, 0));
    }

    @Test
    void recipesShareAnOutputTargetAndWaitUntilAnotherWorkersClaimExpires() {
        ResourceLocation bamboo = recipe("bamboo", new ItemStack(Items.STICK), Ingredient.of(Items.BAMBOO));
        when(knowledge.known()).thenReturn(ImmutableSet.of(sticks, bamboo, bowls));
        production.add(Map.of(STICK, 1, BOWL, 0));
        assertTrue(production.claim(STICK, UUID.randomUUID(), 4, 0));
        assertNull(select());
        when(level.getGameTime()).thenReturn(2400L);
        assertTrue(Set.of(sticks, bamboo).contains(select()));
        assertTrue(production.hasClaim(STICK, villagerId, 2400));
    }

    @Test
    void randomizesWithinEachPriority() {
        assertEquals(Set.of(sticks, bowls), sample());
        production.add(Map.of(STICK, 1, BOWL, 200));
        assertEquals(Set.of(sticks, bowls), sample());
        production.remove(BOWL);
        assertEquals(Set.of(sticks), sample());
    }

    private Set<ResourceLocation> sample() {
        Set<ResourceLocation> selections = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            selections.add(select());
            CraftingOrder.cancel(villager);
        }
        return selections;
    }

    @Test
    void missingIngredientIsLoggedAndReleasesClaimEvenWithoutStorage() {
        production.add(Map.of(STICK, 1));
        assertEquals(sticks, select());
        new HasResources().doTick(level, villager);
        var wanted = brain.getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElseThrow();
        assertEquals(2, wanted.getAmount());
        try (var events = mockStatic(VillagerActivityEvent.class)) {
            new IsItemInStorage().doTick(level, villager);
            events.verify(() -> VillagerActivityEvent.publish(villager, VillagerActivity.Type.OBSERVATION,
                    "is_item_in_storage", 0, Map.of(VillagerActivity.RESULT, "missing",
                            VillagerActivity.TARGET_NAME, Items.OAK_PLANKS.getDescriptionId())));
        }
        assertNull(CraftingOrder.current(villager));
        assertFalse(production.hasClaim(STICK, villagerId, 0));
        assertTrue(StorageSearch.isOnCooldown(brain, wanted, 0));
        when(inventory.getItem(0)).thenReturn(new ItemStack(Items.OAK_PLANKS));
        assertEquals(bowls, select());
        CraftingOrder.cancel(villager);
        when(inventory.getItem(0)).thenReturn(new ItemStack(Items.OAK_PLANKS, 2));
        assertEquals(sticks, select());
        CraftingOrder.cancel(villager);
        when(inventory.getItem(0)).thenReturn(ItemStack.EMPTY);
        when(level.getGameTime()).thenReturn(18000L);
        assertEquals(sticks, select());
    }

    @Test
    void offDutyCraftersDropIngredientSearchesAndDoNotReserveProduction() {
        production.add(Map.of(STICK, 1));
        assertEquals(sticks, select());
        new HasResources().doTick(level, villager);
        assertTrue(brain.hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get()));
        brain.setActiveActivityIfPossible(Activity.REST);
        assertNull(select());
        assertFalse(brain.hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get()));
        assertNull(select());
        assertFalse(production.hasClaim(STICK, villagerId, 0));
        brain.setActiveActivityIfPossible(Activity.WORK);
        assertEquals(sticks, select());
    }
}
