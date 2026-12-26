package org.sosly.villagetale.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.command.villager.RecipeCommand;
import org.sosly.villagetale.data.CraftingMethod;
import org.sosly.villagetale.data.RecipeManager;
import org.sosly.villagetale.helper.ContainerHelper;
import org.sosly.villagetale.profession.professions.Smelter;
import org.sosly.villagetale.zone.ZoneRegistry;
import org.sosly.villagetale.zone.type.Foundry;

@GameTestHolder(VillageTale.MOD_ID)
@PrefixGameTestTemplate(false)
public class SmelterGameTest {
    @GameTest(template = "empty", timeoutTicks = 450)
    public static void charcoalRequiresFurnaceFuel(GameTestHelper helper) {
        checkWorkstation(helper, "charcoal", Blocks.FURNACE, Items.OAK_LOG, Items.CHARCOAL);
    }

    @GameTest(template = "empty", timeoutTicks = 450)
    public static void ironRequiresBlastFurnaceFuel(GameTestHelper helper) {
        checkWorkstation(helper, "iron_ingot_from_blasting_raw_iron", Blocks.BLAST_FURNACE, Items.RAW_IRON, Items.IRON_INGOT);
    }

    private static void checkWorkstation(GameTestHelper helper, String name, Block block, Item input, Item output) {
        ServerLevel level = helper.getLevel();
        Villager villager = EntityTypes.VILLAGER.get().create(level);
        villager.setProfession(Smelter.ID);
        helper.assertTrue(villager.getProfession().getID().equals(Smelter.ID), "Smelter must be registered");
        ResourceLocation id = new ResourceLocation("minecraft", name);
        helper.assertTrue(RecipeCommand.addRecipe(level, villager, id).isSuccess(), "Smelter must learn " + id);
        Recipe<?> recipe = level.getRecipeManager().byKey(id).orElseThrow();
        RecipeManager manager = RecipeManager.getInstance();
        helper.assertTrue(manager.getCraftingMethod(recipe) == CraftingMethod.CONTAINER, "Must use real inventories");
        helper.assertTrue(manager.getCraftingBlock(recipe).orElseThrow() == block, "Wrong workstation for " + id);
        helper.assertTrue(manager.requiresFuel(recipe), "Workstation must require fuel");
        helper.assertTrue(manager.getFuelItems(recipe).orElseThrow().matches(Items.COAL), "Coal must be valid fuel");

        BlockPos local = new BlockPos(1, 1, 1);
        helper.setBlock(local, block);
        BlockPos pos = helper.absolutePos(local);
        helper.assertTrue(ZoneRegistry.INSTANCE.type(Foundry.ID).isPOI(level, pos), "Foundry must claim workstation");
        Container furnace = (Container) level.getBlockEntity(pos);
        int inputSlot = manager.getInputSlots(recipe)[0];
        int outputSlot = manager.getOutputSlots(recipe)[0];
        int fuelSlot = manager.getFuelSlot(recipe).orElseThrow();
        ContainerHelper.placeItemInSlot(level, pos, inputSlot, new ItemStack(input));
        helper.runAfterDelay(210, () -> {
            helper.assertTrue(furnace.getItem(inputSlot).is(input), "Unfueled furnace must retain input");
            helper.assertTrue(furnace.getItem(outputSlot).isEmpty(), "Unfueled furnace must not produce output");
            ContainerHelper.placeItemInSlot(level, pos, fuelSlot, new ItemStack(Items.COAL));
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(furnace.getItem(outputSlot).is(output), "Expected " + output);
            helper.assertTrue(furnace.getItem(inputSlot).isEmpty(), "Input must be consumed");
            helper.assertTrue(furnace.getItem(fuelSlot).isEmpty(), "Fuel must be consumed");
        });
    }
}
