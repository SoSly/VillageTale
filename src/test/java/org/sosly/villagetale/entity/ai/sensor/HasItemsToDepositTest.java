package org.sosly.villagetale.entity.ai.sensor;

import com.google.common.collect.ImmutableList;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraftforge.registries.RegistryObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.sosly.villagetale.api.IProfession;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.data.WantedItem;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.VillagerInventory;
import org.sosly.villagetale.entity.ai.StorageSearch;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.profession.professions.Blacksmith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class HasItemsToDepositTest {
    private static final List<RegistryObject<? extends MemoryModuleType<?>>> TEMPORARY_MEMORIES = new ArrayList<>();
    private static final ResourceLocation RECIPE = new ResourceLocation("minecraft", "iron_sword");
    private static List<RegistryObject<? extends MemoryModuleType<?>>> memories;
    private final ServerLevel level = mock(ServerLevel.class);
    private final Villager villager = mock(Villager.class);
    private final VillagerInventory inventory = mock(VillagerInventory.class);
    private final Recipe<?> recipe = mock(Recipe.class);
    private final IVillageZone workplace = mock(IVillageZone.class);
    private Brain<Villager> brain;

    @BeforeAll
    static void bootstrap() throws ReflectiveOperationException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        memories = List.of(MemoryModuleTypes.VILLAGE, MemoryModuleTypes.CURRENT_RECIPE,
                MemoryModuleTypes.ITEMS_TO_DEPOSIT, MemoryModuleTypes.DEPOSIT_ATTEMPTS, MemoryModuleTypes.WANTED_ITEM,
                MemoryModuleTypes.FOUND_ITEM, MemoryModuleTypes.ALREADY_SCANNED_STORAGES,
                MemoryModuleTypes.COULD_NOT_FIND_ITEM);
        Field value = RegistryObject.class.getDeclaredField("value");
        value.setAccessible(true);
        for (var memory : memories) {
            if (!memory.isPresent()) {
                value.set(memory, new MemoryModuleType<>(Optional.empty()));
                TEMPORARY_MEMORIES.add(memory);
            }
        }
    }

    @AfterAll
    static void clearRegistrations() throws ReflectiveOperationException {
        Field value = RegistryObject.class.getDeclaredField("value");
        value.setAccessible(true);
        for (var memory : TEMPORARY_MEMORIES) {
            value.set(memory, null);
        }
        TEMPORARY_MEMORIES.clear();
    }

    @BeforeEach
    void setUp() {
        var types = ImmutableList.<MemoryModuleType<?>>builder();
        memories.forEach(memory -> types.add(memory.get()));
        brain = new Brain<>(types.build(), List.of(), ImmutableList.of(), () -> null);
        brain.setMemory(MemoryModuleTypes.VILLAGE.get(), UUID.randomUUID());
        brain.setMemory(MemoryModuleTypes.CURRENT_RECIPE.get(), RECIPE);
        when(villager.getBrain()).thenReturn(brain);
        when(villager.getUUID()).thenReturn(UUID.randomUUID());
        when(villager.level()).thenReturn(level);
        when(villager.getProfession()).thenReturn(new Blacksmith());
        when(villager.getInventory()).thenReturn(inventory);
        RecipeManager recipes = mock(RecipeManager.class);
        when(level.getRecipeManager()).thenReturn(recipes);
        doReturn(Optional.of(recipe)).when(recipes).byKey(RECIPE);
        ingredients(Ingredient.of(Items.IRON_INGOT), Ingredient.of(Items.IRON_INGOT), Ingredient.of(Items.STICK));
    }

    @Test
    void threeSlotBlacksmithStopsRequestingIronWithoutReturningIt() {
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        carrying(new ItemStack(Items.BREAD), iron, new ItemStack(Items.STICK));
        scan();
        var request = brain.getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElseThrow();
        assertTrue(request.getMatcher().test(iron));
        assertTrue(deposits().isEmpty());

        iron.grow(1);
        scan();
        assertFalse(brain.hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get()));
        assertTrue(deposits().isEmpty());
    }

    @Test
    void rebuildingARecipeSkipsTheMissingIngredientUntilItsCooldownExpires() {
        carrying(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
        scan();
        var first = brain.getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElseThrow();
        StorageSearch.failed(brain, first, 0);
        scan();
        var second = brain.getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElseThrow();
        assertNotEquals(first.getSearchKey(), second.getSearchKey());
        StorageSearch.failed(brain, second, 100);
        when(level.getGameTime()).thenReturn(18000L);
        scan();
        assertEquals(first.getSearchKey(), brain.getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElseThrow().getSearchKey());
    }

    @Test
    void depositsOnlyTheSurplusEvenWithSpaceLeft() {
        carrying(new ItemStack(Items.IRON_INGOT, 5), new ItemStack(Items.STICK), ItemStack.EMPTY);
        scan();
        assertEquals(Map.of(BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT), 3), deposits());
    }

    @Test
    void clearingTheRecipeReleasesItsIngredients() {
        carrying(new ItemStack(Items.BREAD), new ItemStack(Items.IRON_INGOT, 2), new ItemStack(Items.STICK));
        scan();
        assertTrue(deposits().isEmpty());
        brain.eraseMemory(MemoryModuleTypes.CURRENT_RECIPE.get());
        scan();
        assertEquals(Map.of(BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT), 2,
                BuiltInRegistries.ITEM.getKey(Items.STICK), 1), deposits());
    }

    @Test
    void aRecipeSelectedOnTheWayToStorageProtectsItsInputs() {
        brain.eraseMemory(MemoryModuleTypes.CURRENT_RECIPE.get());
        carrying(new ItemStack(Items.IRON_INGOT, 3), new ItemStack(Items.STICK), new ItemStack(Items.BREAD));
        scan();
        var queued = deposits();
        assertEquals(2, queued.size());

        brain.setMemory(MemoryModuleTypes.CURRENT_RECIPE.get(), RECIPE);
        assertEquals(Map.of(BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT), 1),
                InventoryHelper.limitDepositToSurplus(villager, queued));
    }

    @Test
    void workplaceFilterDoesNotHideRequiredIngredientsFromDepositChecks() {
        when(workplace.getFilter()).thenReturn(List.of(new ItemStack(Items.IRON_INGOT)));
        carrying(new ItemStack(Items.IRON_INGOT, 3), new ItemStack(Items.STICK), ItemStack.EMPTY);
        scan();
        assertEquals(Map.of(BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT), 1), deposits());
    }

    @Test
    void edibleIngredientsStillCountTowardTheFoodAllowance() {
        ingredients(Ingredient.of(Items.CARROT));
        carrying(new ItemStack(Items.CARROT, 5));
        scan();
        assertEquals(Map.of(BuiltInRegistries.ITEM.getKey(Items.CARROT), 2), deposits());
    }

    @Test
    void interchangeablePlanksShareOneRequirement() {
        Ingredient plank = Ingredient.of(Items.OAK_PLANKS, Items.BIRCH_PLANKS);
        ingredients(plank, plank);
        carrying(new ItemStack(Items.OAK_PLANKS, 2), new ItemStack(Items.BIRCH_PLANKS, 2), ItemStack.EMPTY);
        scan();
        assertEquals(2, deposits().values().stream().mapToInt(Integer::intValue).sum());
        assertFalse(brain.hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get()));
    }

    @Test
    void retainsThreeFoodAndProfessionToolsAlongsideIngredients() {
        IProfession profession = mock(IProfession.class);
        when(profession.getTools()).thenReturn(List.of(new WantedItem(Items.IRON_AXE, 1, 0)));
        when(villager.getProfession()).thenReturn(profession);
        carrying(new ItemStack(Items.BREAD, 5), new ItemStack(Items.IRON_AXE),
                new ItemStack(Items.IRON_INGOT, 2), new ItemStack(Items.STICK));
        scan();
        assertEquals(Map.of(BuiltInRegistries.ITEM.getKey(Items.BREAD), 2), deposits());
    }

    private void ingredients(Ingredient... inputs) {
        when(recipe.getIngredients()).thenReturn(NonNullList.of(Ingredient.EMPTY, inputs));
    }

    private void carrying(ItemStack... stacks) {
        when(inventory.getContainerSize()).thenReturn(stacks.length);
        for (int slot = 0; slot < stacks.length; slot++) {
            when(inventory.getItem(slot)).thenReturn(stacks[slot]);
        }
    }

    private void scan() {
        try (MockedStatic<VillagesHelper> villages = mockStatic(VillagesHelper.class)) {
            villages.when(() -> VillagesHelper.getWorkplaceZone(level, villager)).thenReturn(workplace);
            new HasResources().doTick(level, villager);
            new HasItemsToDeposit().doTick(level, villager);
        }
    }

    private Map<ResourceLocation, Integer> deposits() {
        return brain.getMemory(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get()).orElse(Map.of());
    }
}
