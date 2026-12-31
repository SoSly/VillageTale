package org.sosly.villagetale.entity.ai.behavior;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.CraftingMethod;
import org.sosly.villagetale.data.LivingEntityFoodData;
import org.sosly.villagetale.data.RecipeManager;
import org.sosly.villagetale.data.VillagerStats;
import org.sosly.villagetale.entity.ai.CraftingOrder;
import org.sosly.villagetale.entity.ai.CraftingTest;
import org.sosly.villagetale.helper.ContainerHelper;
import org.sosly.villagetale.helper.ItemMatcher;
import org.sosly.villagetale.helper.VillagePlayer;
import org.sosly.villagetale.profession.professions.Blacksmith;
import org.sosly.villagetale.profession.professions.Carpenter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.intThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CraftRecipeItemTest extends CraftingTest {
    private static final ResourceLocation PICKAXE = ResourceLocation.withDefaultNamespace("wooden_pickaxe");
    private final CraftRecipeItem behavior = mock(CraftRecipeItem.class, CALLS_REAL_METHODS);
    private Recipe<?> recipe = mock(Recipe.class);
    private final RandomSource random = mock(RandomSource.class);
    private final LivingEntityFoodData food = mock(LivingEntityFoodData.class);
    private final VillagerStats stats = new VillagerStats();
    private final ItemStack planks = new ItemStack(Items.OAK_PLANKS, 3);
    private final ItemStack stick = new ItemStack(Items.STICK);
    private final double originalDistance = CommonConfig.interactionDistance;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        CommonConfig.interactionDistance = 4.5;
        when(inventory.getContainerSize()).thenReturn(2);
        when(inventory.getItem(0)).thenReturn(planks);
        when(inventory.getItem(1)).thenReturn(stick);
        when(recipe.getResultItem(null)).thenReturn(new ItemStack(Items.WOODEN_PICKAXE));
        when(villager.getStats()).thenReturn(stats);
        when(villager.getProfession()).thenReturn(new Carpenter());
        when(villager.getFoodData()).thenReturn(food);
        when(villager.getRandom()).thenReturn(random);
        when(villager.blockPosition()).thenReturn(BlockPos.ZERO);
        when(villager.getLookControl()).thenReturn(mock(LookControl.class));

        when(workplace.claim(eq(BlockPos.ZERO), eq(villagerId), anyInt(), eq(0L))).thenReturn(true);
        setField("workplace", workplace);
        setField("workstation", BlockPos.ZERO);
        setField("workstationFilter", (Predicate<BlockState>) state -> true);
        var ingredients = NonNullList.of(Ingredient.EMPTY, Ingredient.of(Items.OAK_PLANKS), Ingredient.of(Items.OAK_PLANKS),
                Ingredient.of(Items.OAK_PLANKS), Ingredient.of(Items.STICK));
        when(recipe.getIngredients()).thenReturn(ingredients);
        setField("ingredients", ingredients);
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
        production.add(Map.of(PICKAXE, 1));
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
            assertTrue(production.hasClaim(PICKAXE, villagerId, 2400));
            verify(workplace, never()).release(BlockPos.ZERO);
            verify(villager).storeWorkOutput(output);
            verify(random).nextDouble();
            behavior.tickOrStop(level, villager, 200);
        }
        assertFalse(production.hasClaim(PICKAXE, villagerId, 200));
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
        production.add(Map.of(PICKAXE, 1));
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
        assertFalse(production.hasClaim(PICKAXE, villagerId, 30));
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
    void blacksmithStrikesOncePerAxeInputButNotForTheOutput() throws ReflectiveOperationException {
        Blacksmith smith = mock(Blacksmith.class, CALLS_REAL_METHODS);
        doReturn(Optional.empty()).when(smith).getCraftingSound(recipe);
        when(villager.getProfession()).thenReturn(smith);
        when(villager.getInventory().getItem(0)).thenReturn(new ItemStack(Items.IRON_INGOT, 3));
        stick.setCount(2);
        Ingredient iron = Ingredient.of(Items.IRON_INGOT);
        Ingredient handle = Ingredient.of(Items.STICK);
        setField("ingredients", List.of(iron, iron, handle, iron, handle));
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        when(recipe.getResultItem(null)).thenReturn(axe);
        start(CraftingMethod.FAKE);

        for (int action = 1; action <= 5; action++) {
            int strikeTick = action * 39;
            tickFromTo(strikeTick - 38, strikeTick - 1);
            verify(smith, times(action - 1)).getCraftingSound(recipe);
            behavior.tickOrStop(level, villager, strikeTick);
            verify(smith, times(action)).getCraftingSound(recipe);
        }
        tickFromTo(196, 233);
        verify(villager, never()).storeWorkOutput(any());
        behavior.tickOrStop(level, villager, 234);
        verify(villager).storeWorkOutput(axe);
        verify(villager, times(5)).swing(InteractionHand.MAIN_HAND);
        verify(smith, times(5)).getCraftingSound(recipe);
    }

    @Test
    void oneItemCannotPayForThreeIdenticalInputs() throws ReflectiveOperationException {
        start(CraftingMethod.FAKE);
        setField("craftingTicks", 194);
        planks.setCount(1);
        behavior.tickOrStop(level, villager, 195);
        verifyNoInteractions(random, food);
        verify(villager, never()).storeWorkOutput(any());
        assertEquals(1, planks.getCount());
        assertEquals(1, stick.getCount());
    }

    @Test
    void upgradesActualGearInRecipeOrderAndConsumesOneOfEachInput() throws ReflectiveOperationException {
        SmithingTransformRecipe upgrade = new SmithingTransformRecipe(
                Ingredient.of(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE), Ingredient.of(Items.DIAMOND_PICKAXE),
                Ingredient.of(Items.NETHERITE_INGOT), new ItemStack(Items.NETHERITE_PICKAXE));
        ItemStack base = new ItemStack(Items.DIAMOND_PICKAXE);
        base.set(DataComponents.CUSTOM_NAME, Component.literal("Old Faithful"));
        base.setDamageValue(101);
        Holder<Enchantment> efficiency = Holder.direct(mock(Enchantment.class));
        base.enchant(efficiency, 4);
        ItemStack ingots = new ItemStack(Items.NETHERITE_INGOT, 2);
        ItemStack templates = new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 2);
        when(inventory.getContainerSize()).thenReturn(3);
        when(inventory.getItem(0)).thenReturn(ingots);
        when(inventory.getItem(1)).thenReturn(templates);
        when(inventory.getItem(2)).thenReturn(base);
        when(level.getBlockState(BlockPos.ZERO)).thenReturn(Blocks.SMITHING_TABLE.defaultBlockState());
        setField("workstationFilter", new Blacksmith().getWorkstationFilter(upgrade));
        recipe = upgrade;
        setField("ingredients", ItemMatcher.smithingInputs(upgrade));
        start(CraftingMethod.FAKE);
        setField("craftingTicks", 155);
        behavior.tickOrStop(level, villager, 156);

        ArgumentCaptor<ItemStack> result = ArgumentCaptor.forClass(ItemStack.class);
        verify(villager).storeWorkOutput(result.capture());
        assertEquals(Items.NETHERITE_PICKAXE, result.getValue().getItem());
        assertEquals("Old Faithful", result.getValue().getHoverName().getString());
        assertEquals(101, result.getValue().getDamageValue());
        assertEquals(4, EnchantmentHelper.getItemEnchantmentLevel(efficiency, result.getValue()));
        assertEquals(1, templates.getCount());
        assertEquals(1, ingots.getCount());
        assertEquals(0, base.getCount());
    }

    @Test
    void replacingTheAnvilWithACraftingTableStopsWorkBeforeConsumption() throws ReflectiveOperationException {
        setField("workstationFilter", new Blacksmith().getWorkstationFilter(recipe));
        when(level.getBlockState(BlockPos.ZERO)).thenReturn(Blocks.CRAFTING_TABLE.defaultBlockState());
        start(CraftingMethod.FAKE);
        setField("craftingTicks", 194);
        behavior.tickOrStop(level, villager, 195);
        verify(behavior).doStop(level, villager, 195);
        verifyNoInteractions(random, food);
        verify(villager, never()).storeWorkOutput(any());
        assertEquals(3, planks.getCount());
        assertEquals(1, stick.getCount());
    }

    @Test
    void interactionRetainsClaimUntilTheWorkstationIsUsed() throws ReflectiveOperationException {
        production.add(Map.of(PICKAXE, 1));
        BlockState state = mock(BlockState.class);
        when(level.getBlockState(BlockPos.ZERO)).thenReturn(state);
        when(state.useItemOn(any(), eq(level), any(), eq(InteractionHand.MAIN_HAND), any())).thenAnswer(call -> {
            assertTrue(production.hasClaim(PICKAXE, villagerId, 39));
            return ItemInteractionResult.SUCCESS;
        });
        start(CraftingMethod.INTERACTION);
        try (var players = mockConstruction(VillagePlayer.class, (player, context) -> when(player.getEyePosition()).thenReturn(Vec3.ZERO))) {
            tickFromTo(1, 39);
        }
        verify(food).addExhaustion(0.2F);
        verify(workplace).release(BlockPos.ZERO);
        assertFalse(production.hasClaim(PICKAXE, villagerId, 39));
        assertNull(CraftingOrder.current(villager));
    }

    @Test
    void failedInteractionDoesNotTouchTheWorkstation() throws ReflectiveOperationException {
        production.add(Map.of(PICKAXE, 1));
        start(CraftingMethod.INTERACTION);
        when(random.nextDouble()).thenReturn(0.8);
        when(random.nextInt(4)).thenReturn(0);
        tickFromTo(1, 38);
        verifyNoInteractions(random, food);
        behavior.tickOrStop(level, villager, 39);
        verify(level, never()).clip(any());
        assertFailure(2, 1, 0.2F, 39);
        assertFalse(production.hasClaim(PICKAXE, villagerId, 39));
    }

    @Test
    void losingTheWorkstationReleasesOnlyTheProductionClaim() throws ReflectiveOperationException {
        production.add(Map.of(PICKAXE, 1));
        when(workplace.claim(eq(BlockPos.ZERO), eq(villagerId), anyInt(), eq(0L))).thenReturn(false);
        start(CraftingMethod.FAKE);
        assertFalse(production.hasClaim(PICKAXE, villagerId, 0));
        assertNull(CraftingOrder.current(villager));
        verify(workplace, never()).release(BlockPos.ZERO);
    }

    @Test
    void loweredTargetHonorsOneCraftButDeniesTheNext() throws ReflectiveOperationException {
        production.add(Map.of(PICKAXE, 1));
        planks.setCount(6);
        stick.setCount(2);
        start(CraftingMethod.FAKE);
        production.edit(PICKAXE, 0);
        setField("craftingTicks", 194);
        behavior.tickOrStop(level, villager, 195);
        verify(villager).storeWorkOutput(any());
        assertEquals(3, planks.getCount());
        assertFalse(production.hasClaim(PICKAXE, villagerId, 195));
        assertNull(CraftingOrder.current(villager));
        verify(workplace).release(BlockPos.ZERO);
    }

    @Test
    void shiftEndStopsHandlingWithoutConsumingIngredients() throws ReflectiveOperationException {
        production.add(Map.of(PICKAXE, 1));
        start(CraftingMethod.FAKE);
        brain.setActiveActivityIfPossible(Activity.REST);
        behavior.tickOrStop(level, villager, 1);
        assertFalse(production.hasClaim(PICKAXE, villagerId, 1));
        assertNull(CraftingOrder.current(villager));
        verify(workplace).release(BlockPos.ZERO);
        verifyNoInteractions(random, food);
    }

    @Test
    void expiredClaimCannotPayForAnotherExecution() throws ReflectiveOperationException {
        production.add(Map.of(PICKAXE, 1));
        start(CraftingMethod.FAKE);
        setField("craftingTicks", 194);
        setField("timing", WorkstationTiming.start(2300, 200, 5, stats.getIntellect()));
        behavior.tickOrStop(level, villager, 2400);
        assertNull(CraftingOrder.current(villager));
        verifyNoInteractions(random, food);
        verify(villager, never()).storeWorkOutput(any());
    }

    private void start(CraftingMethod method) throws ReflectiveOperationException {
        CraftingOrder order = spy(new CraftingOrder(production, new RecipeHolder<>(ResourceLocation.parse("test:craft"), recipe), recipe.getResultItem(null)));
        doReturn(true).when(order).stillAssigned(level, villager);
        assertTrue(order.claim(villager, 0));
        setField("order", order);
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
