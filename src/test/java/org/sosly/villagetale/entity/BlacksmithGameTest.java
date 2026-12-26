package org.sosly.villagetale.entity;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IProfession;
import org.sosly.villagetale.api.IZoneType;
import org.sosly.villagetale.profession.ProfessionRegistry;
import org.sosly.villagetale.profession.professions.Blacksmith;
import org.sosly.villagetale.profession.professions.Carpenter;
import org.sosly.villagetale.profession.professions.Tanner;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.ZoneRegistry;
import org.sosly.villagetale.zone.type.Smithy;

@GameTestHolder(VillageTale.MOD_ID)
@PrefixGameTestTemplate(false)
public class BlacksmithGameTest {
    @GameTest(template = "empty")
    public static void smithySeparatesForgingFromUpgrades(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Villager villager = EntityTypes.VILLAGER.get().create(level);
        villager.setProfession(Blacksmith.ID);
        IProfession smith = villager.getProfession();
        IZoneType smithy = ZoneRegistry.INSTANCE.type(Smithy.ID);
        helper.assertTrue(smith.isValidWorkZone(new Zone(level, UUID.randomUUID(), null, 1, null, smithy)), "Missing Smithy link");
        Recipe<?> pickaxe = recipe(level, "iron_pickaxe");
        Recipe<?> upgrade = recipe(level, "netherite_pickaxe_smithing");
        helper.assertTrue(smith.getCraftingSound(pickaxe).orElseThrow().equals(SoundEvents.ANVIL_USE.getLocation()), "Expected anvil strikes");
        BlockPos pos = new BlockPos(1, 1, 1);
        for (Block block : List.of(Blocks.ANVIL, Blocks.CHIPPED_ANVIL, Blocks.DAMAGED_ANVIL, Blocks.SMITHING_TABLE, Blocks.CRAFTING_TABLE)) {
            helper.setBlock(pos, block);
            boolean anvil = block != Blocks.SMITHING_TABLE && block != Blocks.CRAFTING_TABLE;
            helper.assertTrue(smithy.isPOI(level, helper.absolutePos(pos)) == (block != Blocks.CRAFTING_TABLE), "Wrong Smithy claim: " + block);
            helper.assertTrue(smith.getWorkstationFilter(pickaxe).test(block.defaultBlockState()) == anvil, "Wrong forging station: " + block);
            helper.assertTrue(smith.getWorkstationFilter(upgrade).test(block.defaultBlockState()) == (block == Blocks.SMITHING_TABLE), "Wrong upgrade station: " + block);
        }
        IProfession carpenter = ProfessionRegistry.INSTANCE.getProfession(Carpenter.ID).orElseThrow();
        helper.assertTrue(carpenter.getWorkstationFilter(recipe(level, "bow")).test(Blocks.CRAFTING_TABLE.defaultBlockState()), "Carpenter must still use a crafting table");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void blacksmithLearnsGearWithoutTakingOtherTradesRecipes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        IProfession smith = ProfessionRegistry.INSTANCE.getProfession(Blacksmith.ID).orElseThrow();
        for (String id : List.of("stone_axe", "iron_pickaxe", "golden_sword", "diamond_helmet", "netherite_pickaxe_smithing",
                "netherite_helmet_smithing", "bucket", "chain", "shears", "iron_bars", "iron_door", "iron_trapdoor", "flint_and_steel")) {
            helper.assertTrue(smith.canLearnRecipe(recipe(level, id), level.registryAccess()), "Blacksmith must learn " + id);
        }
        for (String id : List.of("wooden_pickaxe", "bow", "crossbow", "fishing_rod", "leather_helmet")) {
            Recipe<?> recipe = recipe(level, id);
            IProfession owner = ProfessionRegistry.INSTANCE.getProfession(id.equals("leather_helmet") ? Tanner.ID : Carpenter.ID).orElseThrow();
            helper.assertTrue(owner.canLearnRecipe(recipe, level.registryAccess()), "Missing owner for " + id);
            helper.assertFalse(smith.canLearnRecipe(recipe, level.registryAccess()), "Blacksmith must not learn " + id);
        }
        Recipe<?> trim = recipe(level, "coast_armor_trim_smithing_template_smithing_trim");
        helper.assertFalse(smith.canLearnRecipe(trim, level.registryAccess()), "Trim preview is not a craftable chestplate");
        helper.succeed();
    }

    private static Recipe<?> recipe(ServerLevel level, String name) {
        return level.getRecipeManager().byKey(new ResourceLocation("minecraft", name)).orElseThrow();
    }
}
