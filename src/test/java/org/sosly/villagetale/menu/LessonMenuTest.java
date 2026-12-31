package org.sosly.villagetale.menu;

import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.sosly.villagetale.api.IProfession;
import org.sosly.villagetale.data.RecipeKnowledge;
import org.sosly.villagetale.data.RecipeManager;
import org.sosly.villagetale.data.VillagerStats;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.menu.LessonMenu.Result;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class LessonMenuTest {
    private final ResourceLocation id = ResourceLocation.parse("stick");
    private final Villager resident = mock(Villager.class);
    private final IProfession profession = mock(IProfession.class);
    private final ServerLevel level = mock(ServerLevel.class);
    private final LessonStation station = new LessonStation(RecipeType.CRAFTING, Blocks.CRAFTING_TABLE);
    private final RecipeKnowledge knowledge = new RecipeKnowledge(new VillagerStats());
    private final CraftingContainer grid = new TransientCraftingContainer(mock(AbstractContainerMenu.class), 3, 3);
    private MockedStatic<RecipeManager> mappings;
    private ShapedRecipe recipe;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void setUp() {
        // CHECKSTYLE:OFF RegexpSingleline - both recipe managers share a name
        var recipes = new net.minecraft.world.item.crafting.RecipeManager(RegistryAccess.EMPTY);
        // CHECKSTYLE:ON
        recipe = new ShapedRecipe("", CraftingBookCategory.MISC, new ShapedRecipePattern(1, 2,
                NonNullList.withSize(2, Ingredient.of(Items.OAK_PLANKS)), Optional.empty()), new ItemStack(Items.STICK, 4));
        recipes.replaceRecipes(List.of(new RecipeHolder<>(id, recipe)));
        when(level.getRecipeManager()).thenReturn(recipes);
        when(level.registryAccess()).thenReturn(RegistryAccess.EMPTY);
        when(resident.getProfession()).thenReturn(profession);
        when(resident.getRecipeKnowledge()).thenReturn(knowledge);
        when(profession.supportsRecipeTeaching()).thenReturn(true);
        when(profession.canLearnRecipe(recipe, RegistryAccess.EMPTY)).thenReturn(true);
        RecipeManager blocks = mock(RecipeManager.class);
        mappings = mockStatic(RecipeManager.class);
        mappings.when(RecipeManager::getInstance).thenReturn(blocks);
        when(blocks.getCraftingBlock(recipe)).thenReturn(Optional.of(Blocks.CRAFTING_TABLE));
        grid.setItem(1, new ItemStack(Items.OAK_PLANKS, 4));
        grid.setItem(4, new ItemStack(Items.OAK_PLANKS));
    }

    @AfterEach
    void close() {
        mappings.close();
    }

    @Test
    void learnsOnceFromTheActualGridWithoutCraftingOrConsumingAnything() {
        assertEquals(List.of(station), LessonStation.available(level, profession));
        assertEquals(Result.LEARNED, LessonMenu.demonstrate(level, resident, station, grid, id));
        assertEquals(Result.KNOWN, LessonMenu.demonstrate(level, resident, station, grid, id));
        assertEquals(5, grid.countItem(Items.OAK_PLANKS));
        assertEquals(0, grid.countItem(Items.STICK));
        assertTrue(RecipeKnowledge.deserializeNBT(knowledge.serializeNBT(), new VillagerStats()).knows(level, id));
    }

    @Test
    void rejectsMismatchedRecipeIdsWrongStationsAndMissingIngredients() {
        assertEquals(Result.INVALID, LessonMenu.demonstrate(level, resident, station, grid, ResourceLocation.parse("bread")));
        LessonStation furnace = new LessonStation(RecipeType.SMELTING, Blocks.FURNACE);
        assertEquals(Result.INVALID, LessonMenu.demonstrate(level, resident, furnace, grid, id));
        grid.removeItem(4, 1);
        assertEquals(Result.INVALID, LessonMenu.demonstrate(level, resident, station, grid, id));
        assertTrue(knowledge.known().isEmpty());
    }

    @Test
    void rechecksProfessionAndCapacityAtDemonstrationTime() {
        when(profession.supportsRecipeTeaching()).thenReturn(false);
        assertTrue(LessonStation.available(level, profession).isEmpty());
        assertEquals(Result.RESTRICTED, LessonMenu.demonstrate(level, resident, station, grid, id));
        when(profession.supportsRecipeTeaching()).thenReturn(true);
        when(profession.canLearnRecipe(recipe, RegistryAccess.EMPTY)).thenReturn(false);
        assertEquals(Result.RESTRICTED, LessonMenu.demonstrate(level, resident, station, grid, id));
        when(profession.canLearnRecipe(recipe, RegistryAccess.EMPTY)).thenReturn(true);
        RecipeHolder<?> other = new RecipeHolder<>(ResourceLocation.parse("torch"), new ShapedRecipe("", CraftingBookCategory.MISC,
                new ShapedRecipePattern(1, 1,
                NonNullList.withSize(1, Ingredient.of(Items.COAL)), Optional.empty()), new ItemStack(Items.TORCH)));
        level.getRecipeManager().replaceRecipes(List.of(new RecipeHolder<>(id, recipe), other));
        assertTrue(knowledge.learn(level, other.id()));
        assertEquals(Result.FULL, LessonMenu.demonstrate(level, resident, station, grid, id));
        assertEquals(List.of(other.id()), knowledge.known().asList());
    }
}
