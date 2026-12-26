package org.sosly.villagetale.entity;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.profession.professions.Carpenter;
import org.sosly.villagetale.profession.professions.Cook;

@GameTestHolder(VillageTale.MOD_ID)
@PrefixGameTestTemplate(false)
public class VillagerProfessionGameTest {
    @GameTest(template = "empty")
    public static void onlyChangingProfessionClearsRecipes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Villager villager = EntityTypes.VILLAGER.get().create(level);
        ResourceLocation bread = new ResourceLocation("minecraft", "bread");
        villager.setProfession(Cook.ID);
        helper.assertTrue(villager.getRecipeKnowledge().learn(level, bread), "Cook should learn bread");
        villager.setProfession(Cook.ID);
        helper.assertTrue(villager.getRecipeKnowledge().knows(level, bread), "Same job must keep recipes");

        CompoundTag saved = new CompoundTag();
        villager.addAdditionalSaveData(saved);
        Villager reloaded = EntityTypes.VILLAGER.get().create(level);
        reloaded.readAdditionalSaveData(saved);
        helper.assertTrue(reloaded.getRecipeKnowledge().knows(level, bread), "Reload must keep recipes");
        reloaded.setProfession(Carpenter.ID);
        helper.assertTrue(reloaded.getRecipeKnowledge().known().isEmpty(), "New job must clear recipes");
        reloaded.setProfession(Cook.ID);
        helper.assertTrue(reloaded.getRecipeKnowledge().known().isEmpty(), "Returning must not restore recipes");
        helper.succeed();
    }
}
