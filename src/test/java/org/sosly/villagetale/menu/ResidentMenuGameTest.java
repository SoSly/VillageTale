package org.sosly.villagetale.menu;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.api.capability.IVillagesCapability;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.entity.EntityTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.event.VillagerInteractionHandler;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.profession.professions.Blacksmith;

@GameTestHolder(VillageTale.MOD_ID)
@PrefixGameTestTemplate(false)
public class ResidentMenuGameTest {
    @GameTest(template = "empty")
    public static void conversationWaivesOnlyTheLedgerNotOwnershipOrVillageBounds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        IVillagesCapability villages = level.getCapability(Capabilities.VILLAGES_CAPABILITY).orElseThrow(AssertionError::new);
        IVillageCapability village = level.getChunkAt(pos).getCapability(Capabilities.VILLAGE_CAPABILITY).orElseThrow(AssertionError::new);
        UUID id = villages.createVillage(pos, "Conversation", 1);
        helper.assertTrue(id != null && village.getUUID() == null, "Expected a free village chunk");
        village.setUUID(id);
        village.setName("Conversation");
        ServerPlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Mayor"));
        Villager resident = helper.spawn(EntityTypes.VILLAGER.get(), new BlockPos(1, 1, 1));
        try {
            player.setPos(resident.position());
            resident.setVillage(id);
            helper.assertFalse(LedgerAccess.canConverse(player, id), "Visitors must not have access");
            village.setPlayerPermission(player.getUUID(), IVillageCapability.Permission.OWNER);
            VillagerInteractionHandler.onEntityInteract(new PlayerInteractEvent.EntityInteract(player, InteractionHand.MAIN_HAND, resident));
            helper.assertTrue(player.containerMenu instanceof ConversationMenu && player.containerMenu.stillValid(player), "Empty hand should open a conversation");
            player.containerMenu.clickMenuButton(player, ConversationMenu.INVENTORY);
            helper.assertTrue(player.containerMenu instanceof ExchangeMenu && player.containerMenu.stillValid(player), "Expected a valid exchange");
            village.setPlayerPermission(player.getUUID(), IVillageCapability.Permission.NONE);
            helper.assertFalse(player.containerMenu.stillValid(player), "Revoking ownership must end the exchange");
            village.setPlayerPermission(player.getUUID(), IVillageCapability.Permission.OWNER);
            player.setPos(resident.position().add(48, 0, 0));
            helper.assertFalse(LedgerAccess.canConverse(player, id), "Outside the village");
        } finally {
            player.doCloseContainer();
            village.getPlayerPermissions().remove(player.getUUID());
            resident.discard();
            village.removeVillagerByUUID(resident.getUUID());
            village.setUUID(null);
            villages.removeVillage(id);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void exchangesUseOnlyRealSlotsAndReturnTheCursorOnClose(GameTestHelper helper) {
        ServerPlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "Mayor"));
        Villager resident = EntityTypes.VILLAGER.get().create(helper.getLevel());
        int capacity = resident.getInventory().getContainerSize();
        player.getInventory().setItem(9, new ItemStack(Items.BREAD, 9));
        ExchangeMenu.open(player, resident);
        try {
            ExchangeMenu menu = (ExchangeMenu) player.containerMenu;
            helper.assertTrue(menu.slots.size() == capacity + 36, "Unexpected exchange capacity");
            menu.quickMoveStack(player, capacity);
            helper.assertTrue(resident.getInventory().countItem(Items.BREAD) == 9, "Giving items failed");
            menu.clicked(0, 1, ClickType.PICKUP, player);
            helper.assertTrue(menu.getCarried().getCount() == 5, "Expected half the stack on the cursor");
        } finally {
            player.doCloseContainer();
        }
        helper.assertTrue(player.getInventory().countItem(Items.BREAD) == 5 && resident.getInventory().countItem(Items.BREAD) == 4,
                "Closing the screen lost or duplicated items");
        helper.assertFalse(VillagerInteractionHandler.paused(resident), "Resident was not released");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void smithLessonsReturnInputsOnInterruptAndSuccess(GameTestHelper helper) {
        ServerPlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "Mayor"));
        Villager smith = EntityTypes.VILLAGER.get().create(helper.getLevel());
        smith.setProfession(Blacksmith.ID);
        List<LessonStation> stations = LessonStation.available(helper.getLevel(), smith.getProfession());
        LessonStation crafting = new LessonStation(RecipeType.CRAFTING, Blocks.CRAFTING_TABLE);
        helper.assertTrue(stations.contains(crafting), "Forging needs the crafting grid");
        helper.assertTrue(stations.contains(new LessonStation(RecipeType.SMITHING, Blocks.SMITHING_TABLE)), "Missing smithing upgrades");
        player.getInventory().setItem(9, new ItemStack(Items.IRON_INGOT, 2));
        LessonMenu.open(player, smith, crafting);
        player.containerMenu.quickMoveStack(player, 9);
        player.doCloseContainer();
        helper.assertTrue(player.getInventory().countItem(Items.IRON_INGOT) == 2, "Interrupted lesson lost inputs");
        LessonMenu.open(player, smith, crafting);
        try {
            LessonMenu lesson = (LessonMenu) player.containerMenu;
            int stack = player.getInventory().findSlotMatchingItem(new ItemStack(Items.IRON_INGOT));
            lesson.quickMoveStack(player, stack < 9 ? 36 + stack : stack);
            lesson.clicked(0, 1, ClickType.PICKUP, player);
            lesson.clicked(4, 0, ClickType.PICKUP, player);
            ResourceLocation recipe = new ResourceLocation("shears");
            lesson.teach(player, recipe);
            helper.assertTrue(smith.getRecipeKnowledge().knows(helper.getLevel(), recipe), "Smith did not learn the recipe");
            helper.assertTrue(player.containerMenu instanceof ConversationMenu, "Lesson did not return to conversation");
            helper.assertTrue(player.getInventory().countItem(Items.IRON_INGOT) == 2, "Successful lesson consumed materials");
            helper.assertTrue(player.getInventory().countItem(Items.SHEARS) == 0, "Demonstration produced an item");
        } finally {
            player.doCloseContainer();
        }
        helper.succeed();
    }
}
