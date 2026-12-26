package org.sosly.villagetale.entity.ai.behavior;

import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.CraftingMethod;
import org.sosly.villagetale.data.LivingEntityFoodData;
import org.sosly.villagetale.data.RecipeManager;
import org.sosly.villagetale.data.VillagerStats;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.VillagerInventory;
import org.sosly.villagetale.helper.ContainerHelper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CraftRecipeItemTest {
    private final CraftRecipeItem behavior = mock(CraftRecipeItem.class, CALLS_REAL_METHODS);
    private final ServerLevel level = mock(ServerLevel.class);
    private final Villager villager = mock(Villager.class);
    private final Recipe<?> recipe = mock(Recipe.class);
    private final RandomSource random = mock(RandomSource.class);
    private final LivingEntityFoodData food = mock(LivingEntityFoodData.class);
    private final VillagerStats stats = new VillagerStats();
    private final ItemStack planks = new ItemStack(Items.OAK_PLANKS, 3);
    private final ItemStack stick = new ItemStack(Items.STICK);
    private final double originalDistance = CommonConfig.interactionDistance;

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        CommonConfig.interactionDistance = 4.5;
        VillagerInventory inventory = mock(VillagerInventory.class);
        when(inventory.getContainerSize()).thenReturn(2);
        when(inventory.getItem(0)).thenReturn(planks);
        when(inventory.getItem(1)).thenReturn(stick);
        when(villager.getInventory()).thenReturn(inventory);
        when(villager.getStats()).thenReturn(stats);
        when(villager.getFoodData()).thenReturn(food);
        when(villager.getRandom()).thenReturn(random);
        when(villager.blockPosition()).thenReturn(BlockPos.ZERO);
        doReturn(mock(Brain.class)).when(villager).getBrain();
        when(villager.getLookControl()).thenReturn(mock(LookControl.class));

        setField("claimed", true);
        setField("workstation", BlockPos.ZERO);
        setField("recipe", recipe);
        setField("ingredients", List.of(Ingredient.of(Items.OAK_PLANKS), Ingredient.of(Items.OAK_PLANKS),
                Ingredient.of(Items.OAK_PLANKS), Ingredient.of(Items.STICK)));
        doNothing().when(behavior).onStop(any(), any(), anyLong());
    }

    @AfterEach
    void restoreDistance() {
        CommonConfig.interactionDistance = originalDistance;
    }

    @Test
    void directCraftRollsOnlyAfterTheAnimationAndKeepsFractionalChance() throws ReflectiveOperationException {
        setField("craftingMethod", CraftingMethod.FAKE);
        ItemStack output = new ItemStack(Items.WOODEN_PICKAXE);
        when(recipe.getResultItem(null)).thenReturn(output);
        when(random.nextDouble()).thenReturn(0.7749);
        try (MockedStatic<RecipeManager> managers = mockStatic(RecipeManager.class)) {
            RecipeManager manager = mock(RecipeManager.class);
            managers.when(RecipeManager::getInstance).thenReturn(manager);
            for (int tick = 1; tick <= 60; tick++) {
                behavior.tick(level, villager, tick);
            }
            verifyNoInteractions(random, food);
            assertEquals(3, planks.getCount());
            behavior.tick(level, villager, 61);
        }
        verify(random).nextDouble();
        assertEquals(0, planks.getCount());
        assertEquals(0, stick.getCount());
        verify(villager).storeWorkOutput(output);
        verify(food).addExhaustion(0.3F);
    }

    @Test
    void failedDirectCraftSelectsOneOfFourRecipePositionsAtTheThreshold() throws ReflectiveOperationException {
        setField("craftingMethod", CraftingMethod.FAKE);
        setField("craftingTicks", 60);
        when(random.nextDouble()).thenReturn(0.775);
        when(random.nextInt(4)).thenReturn(2);
        behavior.tick(level, villager, 61);
        assertFailure(2, 1, 0.3F);
    }

    @Test
    void cappedChanceStillFailsBeforeOpeningAContainer() throws ReflectiveOperationException {
        setField("craftingMethod", CraftingMethod.CONTAINER);
        stats.setIntellect(20);
        when(random.nextDouble()).thenReturn(0.99);
        when(random.nextInt(4)).thenReturn(3);
        try (MockedStatic<RecipeManager> managers = mockStatic(RecipeManager.class);
                MockedStatic<ContainerHelper> containers = mockStatic(ContainerHelper.class)) {
            RecipeManager manager = mock(RecipeManager.class);
            managers.when(RecipeManager::getInstance).thenReturn(manager);
            when(manager.getInputSlots(recipe)).thenReturn(new int[] {0, 1, 2, 3});
            behavior.tick(level, villager, 61);
            containers.verifyNoInteractions();
        }
        assertFailure(3, 0, 0.2F);
    }

    @Test
    void doesNotRollWhenAnIngredientIsMissingAtCompletion() throws ReflectiveOperationException {
        setField("craftingMethod", CraftingMethod.FAKE);
        setField("craftingTicks", 60);
        stick.shrink(1);
        behavior.tick(level, villager, 61);
        verifyNoInteractions(random, food);
        verify(villager, never()).storeWorkOutput(any());
        assertEquals(3, planks.getCount());
    }

    @Test
    void failedInteractionDoesNotTouchTheWorkstation() throws ReflectiveOperationException {
        setField("craftingMethod", CraftingMethod.INTERACTION);
        when(random.nextDouble()).thenReturn(0.8);
        when(random.nextInt(4)).thenReturn(0);
        behavior.tick(level, villager, 61);
        verifyNoInteractions(level);
        assertFailure(2, 1, 0.2F);
    }

    private void assertFailure(int remainingPlanks, int remainingSticks, float exhaustion) {
        assertEquals(remainingPlanks, planks.getCount());
        assertEquals(remainingSticks, stick.getCount());
        verify(random).nextDouble();
        verify(random).nextInt(4);
        verify(villager, never()).storeWorkOutput(any());
        verify(food).addExhaustion(exhaustion);
        verify(behavior).doStop(level, villager, 61);
    }

    private void setField(String name, Object value) throws ReflectiveOperationException {
        Field field = CraftRecipeItem.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(behavior, value);
    }
}
