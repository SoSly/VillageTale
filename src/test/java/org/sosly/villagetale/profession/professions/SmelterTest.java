package org.sosly.villagetale.profession.professions;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.command.villager.RecipeCommand;
import org.sosly.villagetale.data.RecipeKnowledge;
import org.sosly.villagetale.data.VillagerStats;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.zone.type.Foundry;
import org.sosly.villagetale.zone.type.Kitchen;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SmelterTest {
    private final Smelter smelter = new Smelter();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void learnsAllBlastingAndOnlyNonFoodSmelting() {
        assertTrue(smelter.supportsRecipeTeaching());
        assertTrue(smelter.canLearnRecipe(recipe(RecipeType.BLASTING, Items.IRON_INGOT), RegistryAccess.EMPTY));
        assertTrue(smelter.canLearnRecipe(recipe(RecipeType.BLASTING, Items.BAKED_POTATO), RegistryAccess.EMPTY));
        assertTrue(smelter.canLearnRecipe(recipe(RecipeType.SMELTING, Items.CHARCOAL), RegistryAccess.EMPTY));
        assertTrue(smelter.canLearnRecipe(recipe(RecipeType.SMELTING, Items.GLASS), RegistryAccess.EMPTY));
        assertFalse(smelter.canLearnRecipe(recipe(RecipeType.SMELTING, Items.COOKED_BEEF), RegistryAccess.EMPTY));
        assertFalse(smelter.canLearnRecipe(recipe(RecipeType.CRAFTING, Items.IRON_INGOT), RegistryAccess.EMPTY));
        assertFalse(smelter.canLearnRecipe(recipe(RecipeType.SMOKING, Items.CHARCOAL), RegistryAccess.EMPTY));
    }

    @Test
    void commandChecksRecipeTypeEvenWhenOutputsMatch() {
        ServerLevel level = mock(ServerLevel.class);
        RecipeManager manager = mock(RecipeManager.class);
        when(level.getRecipeManager()).thenReturn(manager);
        when(level.registryAccess()).thenReturn(RegistryAccess.EMPTY);
        Villager villager = mock(Villager.class);
        when(villager.getProfession()).thenReturn(smelter);
        when(villager.getDisplayName()).thenReturn(Component.literal("Smelter"));
        when(villager.getRecipeKnowledge()).thenReturn(new RecipeKnowledge(new VillagerStats()));
        ResourceLocation craft = ResourceLocation.withDefaultNamespace("iron_ingot_from_iron_block");
        ResourceLocation smelt = ResourceLocation.fromNamespaceAndPath("example", "custom_iron");
        doReturn(Optional.of(new RecipeHolder<>(craft, recipe(RecipeType.CRAFTING, Items.IRON_INGOT)))).when(manager).byKey(craft);
        doReturn(Optional.of(new RecipeHolder<>(smelt, recipe(RecipeType.SMELTING, Items.IRON_INGOT)))).when(manager).byKey(smelt);

        assertFalse(RecipeCommand.addRecipe(level, villager, craft).isSuccess());
        assertTrue(RecipeCommand.addRecipe(level, villager, smelt).isSuccess());
        assertTrue(villager.getRecipeKnowledge().knows(level, smelt));
    }

    @Test
    void cookStillMatchesByOutput() {
        Cook cook = new Cook();
        cook.onDatapackReload(JsonParser.parseString("{\"learn\":[\"minecraft:cooked_beef\"]}").getAsJsonObject());
        assertTrue(cook.supportsRecipeTeaching());
        assertTrue(cook.canLearnRecipe(recipe(RecipeType.SMELTING, Items.COOKED_BEEF), RegistryAccess.EMPTY));
        assertFalse(cook.canLearnRecipe(recipe(RecipeType.SMELTING, Items.CHARCOAL), RegistryAccess.EMPTY));
    }

    @Test
    void worksOnlyInFoundriesWithRegularAndBlastFurnaces() throws IOException {
        smelter.onDatapackReload(data("professions/smelter"));
        Foundry foundry = new Foundry();
        foundry.onDatapackReload(data("zone_types/foundry"));
        IVillageZone zone = mock(IVillageZone.class);
        when(zone.getType()).thenReturn(foundry);
        assertTrue(smelter.isValidWorkZone(zone));
        when(zone.getType()).thenReturn(new Kitchen());
        assertFalse(smelter.isValidWorkZone(zone));

        ServerLevel level = mock(ServerLevel.class);
        when(level.getBlockState(BlockPos.ZERO)).thenReturn(Blocks.FURNACE.defaultBlockState(),
            Blocks.BLAST_FURNACE.defaultBlockState(), Blocks.SMOKER.defaultBlockState());
        assertTrue(foundry.isPOI(level, BlockPos.ZERO));
        assertTrue(foundry.isPOI(level, BlockPos.ZERO));
        assertFalse(foundry.isPOI(level, BlockPos.ZERO));
    }

    private Recipe<?> recipe(RecipeType<?> type, Item output) {
        Recipe<?> recipe = mock(Recipe.class);
        doReturn(type).when(recipe).getType();
        when(recipe.getResultItem(RegistryAccess.EMPTY)).thenReturn(new ItemStack(output));
        return recipe;
    }

    private JsonObject data(String path) throws IOException {
        try (var reader = new InputStreamReader(getClass().getResourceAsStream("/data/villagetale/" + path + ".json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
