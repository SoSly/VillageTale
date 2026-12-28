package org.sosly.villagetale.menu;

import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkHooks;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.behavior.VillagerBehavior;
import org.sosly.villagetale.entity.ai.sensor.IsHungry;
import org.sosly.villagetale.event.VillagerInteractionHandler;
import org.sosly.villagetale.network.packets.clientbound.VillagerRecipesSync;

public final class ConversationMenu extends ResidentMenu {
    public static final int INVENTORY = 0;
    private final SimpleContainerData stats = new SimpleContainerData(5);
    private final int entityId;
    private final boolean teaching;
    private final List<LessonStation> stations;

    public static void greet(ServerPlayer player, Villager resident) {
        open(player, resident, VillagerBehavior.greeting(resident));
    }

    static void open(ServerPlayer player, Villager resident, Component message) {
        boolean teaching = resident.getProfession().supportsRecipeTeaching();
        List<LessonStation> stations = LessonStation.available(player.serverLevel(), resident.getProfession());
        if (teaching) {
            VillagerRecipesSync.sendToPlayer(resident, player);
        }
        NetworkHooks.openScreen(player, new SimpleMenuProvider((id, inventory, user) ->
                new ConversationMenu(id, resident, resident.getId(), teaching, stations), message), buffer -> {
            buffer.writeVarInt(resident.getId());
            buffer.writeBoolean(teaching);
            buffer.writeCollection(stations, (out, station) -> station.write(out));
        });
        VillagerInteractionHandler.beginConversation(player, resident);
    }

    ConversationMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, null, buffer.readVarInt(), buffer.readBoolean(), buffer.readList(LessonStation::read));
    }

    private ConversationMenu(int id, Villager resident, int entityId, boolean teaching, List<LessonStation> stations) {
        super(TALK.get(), id, resident);
        this.entityId = entityId;
        this.teaching = teaching;
        this.stations = stations;
        addDataSlots(stats);
        updateStats();
    }

    @Override
    public void broadcastChanges() {
        updateStats();
        super.broadcastChanges();
    }

    private void updateStats() {
        if (resident == null) {
            return;
        }
        stats.set(0, Math.round(20 * resident.getHealth() / resident.getMaxHealth()));
        stats.set(1, resident.getFoodData().getFoodLevel());
        stats.set(2, resident.getStats().getPhysique());
        stats.set(3, resident.getStats().getIntellect());
        stats.set(4, resident.getStats().getEndurance());
    }

    public Component feeling() {
        int food = stats.get(1);
        String hunger = food < IsHungry.STARVING_THRESHOLD ? "low" : food < IsHungry.HUNGRY_THRESHOLD ? "medium" : "high";
        return Component.translatable("villagetale.talk.feeling", describe("health", stats.get(0)),
                Component.translatable("villagetale.talk.hunger." + hunger));
    }

    public Component about() {
        return Component.translatable("villagetale.talk.about", describe("physique", stats.get(2)),
                describe("intellect", stats.get(3)), describe("endurance", stats.get(4)));
    }

    private static Component describe(String stat, int value) {
        String band = value <= 6 ? "low" : value <= 13 ? "medium" : "high";
        return Component.translatable("villagetale.talk." + stat + "." + band);
    }

    public int entityId() {
        return entityId;
    }

    public boolean teaching() {
        return teaching;
    }

    public List<LessonStation> stations() {
        return stations;
    }

    public void forget(ServerPlayer player, ResourceLocation recipeId) {
        if (resident.getProfession().supportsRecipeTeaching()) {
            resident.getRecipeKnowledge().forget(recipeId);
            VillagerRecipesSync.sendToPlayer(resident, player);
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (!(player instanceof ServerPlayer server)) {
            return false;
        }
        if (button == INVENTORY) {
            ExchangeMenu.open(server, resident);
            return true;
        }
        if (button < 1 || button > stations.size()) {
            return false;
        }
        LessonStation station = stations.get(button - 1);
        if (!LessonStation.available(server.serverLevel(), resident.getProfession()).contains(station)) {
            open(server, resident, Component.translatable("villagetale.talk.unavailable"));
            return true;
        }
        LessonMenu.open(server, resident, station);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }
}
