package org.sosly.villagetale.entity.ai.behavior;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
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
import org.sosly.villagetale.api.IVillageZone;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.intThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CraftRecipeItemTest {
    private final CraftRecipeItem behavior = mock(CraftRecipeItem.class, CALLS_REAL_METHODS);
    private final ServerLevel level = mock(ServerLevel.class);
    private final Villager villager = mock(Villager.class);
    private final Recipe<?> recipe = mock(Recipe.class);
    private final IVillageZone workplace = mock(IVillageZone.class);
    private final UUID villagerId = UUID.randomUUID();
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

        when(villager.getUUID()).thenReturn(villagerId);
        when(workplace.claim(eq(BlockPos.ZERO), eq(villagerId), anyInt(), eq(0L))).thenReturn(true);
        doNothing().when(behavior).markBusy(any(), anyInt());
        setField("workplace", workplace);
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
        start(CraftingMethod.FAKE);
        ItemStack output = new ItemStack(Items.WOODEN_PICKAXE);
        when(recipe.getResultItem(null)).thenReturn(output);
        when(random.nextDouble()).thenReturn(0.7749);
        try (MockedStatic<RecipeManager> managers = mockStatic(RecipeManager.class)) {
            RecipeManager manager = mock(RecipeManager.class);
            managers.when(RecipeManager::getInstance).thenReturn(manager);
            tickFromTo(1, 194);
            verifyNoInteractions(random, food);
            assertEquals(3, planks.getCount());
            behavior.tickOrStop(level, villager, 195);
        }
        verify(random).nextDouble();
        assertEquals(0, planks.getCount());
        assertEquals(0, stick.getCount());
        verify(villager).storeWorkOutput(output);
        verify(food).addExhaustion(0.3F);
    }

    @Test
    void repeatedCraftsEachWaitForEveryInputAndOneOutputAction() throws ReflectiveOperationException {
        stats.setIntellect(20);
        planks.setCount(6);
        stick.setCount(2);
        ItemStack output = new ItemStack(Items.WOODEN_PICKAXE);
        when(recipe.getResultItem(null)).thenReturn(output);
        start(CraftingMethod.FAKE);
        try (MockedStatic<RecipeManager> managers = mockStatic(RecipeManager.class)) {
            RecipeManager manager = mock(RecipeManager.class);
            managers.when(RecipeManager::getInstance).thenReturn(manager);
            tickFromTo(1, 99);
            verifyNoInteractions(random, food);
            tickFromTo(100, 199);
            verify(villager).storeWorkOutput(output);
            verify(random).nextDouble();
            behavior.tickOrStop(level, villager, 200);
        }
        verify(villager, times(2)).storeWorkOutput(output);
        verify(food, times(2)).addExhaustion(0.3F);
    }

    @Test
    void nineInputsAllowTravelPlusAllTenHandlingActions() throws ReflectiveOperationException {
        planks.setCount(9);
        setField("ingredients", Collections.nCopies(9, Ingredient.of(Items.OAK_PLANKS)));
        ItemStack output = new ItemStack(Items.OAK_PLANKS);
        when(recipe.getResultItem(null)).thenReturn(output);
        start(CraftingMethod.FAKE);
        verify(workplace).claim(eq(BlockPos.ZERO), eq(villagerId), intThat(ticks -> ticks > 590), eq(0L));
        verify(behavior).markBusy(eq(villager), intThat(ticks -> ticks > 590));
        when(villager.blockPosition()).thenReturn(new BlockPos(10, 0, 0));
        tickFromTo(1, 200);
        when(villager.blockPosition()).thenReturn(BlockPos.ZERO);
        try (MockedStatic<RecipeManager> managers = mockStatic(RecipeManager.class)) {
            RecipeManager manager = mock(RecipeManager.class);
            managers.when(RecipeManager::getInstance).thenReturn(manager);
            tickFromTo(201, 589);
            verifyNoInteractions(random, food);
            behavior.tickOrStop(level, villager, 590);
        }
        verify(villager).storeWorkOutput(output);
    }

    @Test
    void failedDirectCraftSelectsOneOfFourRecipePositionsAtTheThreshold() throws ReflectiveOperationException {
        start(CraftingMethod.FAKE);
        setField("craftingTicks", 194);
        when(random.nextDouble()).thenReturn(0.775);
        when(random.nextInt(4)).thenReturn(2);
        behavior.tickOrStop(level, villager, 195);
        assertFailure(2, 1, 0.3F, 195);
    }

    @Test
    void containerLoadsOnlyAfterOneHandlingAction() throws ReflectiveOperationException {
        stats.setIntellect(10);
        start(CraftingMethod.CONTAINER);
        try (MockedStatic<RecipeManager> managers = mockStatic(RecipeManager.class);
                MockedStatic<ContainerHelper> containers = mockStatic(ContainerHelper.class)) {
            RecipeManager manager = mock(RecipeManager.class);
            managers.when(RecipeManager::getInstance).thenReturn(manager);
            when(manager.getInputSlots(recipe)).thenReturn(new int[] {0, 1, 2, 3});
            containers.when(() -> ContainerHelper.placeItemInSlot(eq(level), eq(BlockPos.ZERO), anyInt(), any()))
                    .thenReturn(1);
            tickFromTo(1, 29);
            containers.verifyNoInteractions();
            verifyNoInteractions(random, food);
            behavior.tickOrStop(level, villager, 30);
            containers.verify(() -> ContainerHelper.openContainer(level, BlockPos.ZERO));
        }
        assertEquals(0, planks.getCount());
        assertEquals(0, stick.getCount());
        verify(food).addExhaustion(0.2F);
        verify(workplace).release(BlockPos.ZERO);
    }

    @Test
    void cappedChanceStillFailsBeforeOpeningAContainer() throws ReflectiveOperationException {
        stats.setIntellect(20);
        start(CraftingMethod.CONTAINER);
        when(random.nextDouble()).thenReturn(0.99);
        when(random.nextInt(4)).thenReturn(3);
        try (MockedStatic<RecipeManager> managers = mockStatic(RecipeManager.class);
                MockedStatic<ContainerHelper> containers = mockStatic(ContainerHelper.class)) {
            RecipeManager manager = mock(RecipeManager.class);
            managers.when(RecipeManager::getInstance).thenReturn(manager);
            when(manager.getInputSlots(recipe)).thenReturn(new int[] {0, 1, 2, 3});
            tickFromTo(1, 19);
            verifyNoInteractions(random, food);
            behavior.tickOrStop(level, villager, 20);
            containers.verifyNoInteractions();
        }
        assertFailure(3, 0, 0.2F, 20);
    }

    @Test
    void doesNotRollWhenAnIngredientIsMissingAtCompletion() throws ReflectiveOperationException {
        start(CraftingMethod.FAKE);
        setField("craftingTicks", 194);
        stick.shrink(1);
        behavior.tickOrStop(level, villager, 195);
        verifyNoInteractions(random, food);
        verify(villager, never()).storeWorkOutput(any());
        assertEquals(3, planks.getCount());
    }

    @Test
    void failedInteractionDoesNotTouchTheWorkstation() throws ReflectiveOperationException {
        start(CraftingMethod.INTERACTION);
        when(random.nextDouble()).thenReturn(0.8);
        when(random.nextInt(4)).thenReturn(0);
        tickFromTo(1, 38);
        verifyNoInteractions(random, food);
        behavior.tickOrStop(level, villager, 39);
        verifyNoInteractions(level);
        assertFailure(2, 1, 0.2F, 39);
    }

    private void start(CraftingMethod method) throws ReflectiveOperationException {
        setField("craftingMethod", method);
        behavior.onStart(level, villager, 0);
    }

    private void tickFromTo(int first, int last) {
        for (int tick = first; tick <= last; tick++) {
            behavior.tickOrStop(level, villager, tick);
        }
    }

    private void assertFailure(int remainingPlanks, int remainingSticks, float exhaustion, int tick) {
        assertEquals(remainingPlanks, planks.getCount());
        assertEquals(remainingSticks, stick.getCount());
        verify(random).nextDouble();
        verify(random).nextInt(4);
        verify(villager, never()).storeWorkOutput(any());
        verify(food).addExhaustion(exhaustion);
        verify(behavior).doStop(level, villager, tick);
    }

    private void setField(String name, Object value) throws ReflectiveOperationException {
        Field field = CraftRecipeItem.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(behavior, value);
    }
}
