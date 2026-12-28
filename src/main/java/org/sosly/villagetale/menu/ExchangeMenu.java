package org.sosly.villagetale.menu;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.network.NetworkHooks;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.event.VillagerInteractionHandler;

public final class ExchangeMenu extends ItemMenu {
    private final int capacity;

    static void open(ServerPlayer player, Villager resident) {
        NetworkHooks.openScreen(player, new SimpleMenuProvider((id, inventory, user) ->
                new ExchangeMenu(id, inventory, resident, resident.getInventory()), resident.getName()),
                buffer -> buffer.writeVarInt(resident.getInventory().getContainerSize()));
        VillagerInteractionHandler.beginConversation(player, resident);
    }

    ExchangeMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, null, new SimpleContainer(buffer.readVarInt()));
    }

    private ExchangeMenu(int id, Inventory inventory, Villager resident, Container items) {
        super(EXCHANGE.get(), id, resident);
        capacity = items.getContainerSize();
        for (int i = 0; i < capacity; i++) {
            addSlot(new Slot(items, i, 8 + i % 9 * 18, 20 + i / 9 * 18));
        }
        addPlayerInventory(inventory, inventoryY());
    }

    public int inventoryY() {
        return 35 + (capacity + 8) / 9 * 18;
    }

    @Override
    public boolean stillValid(Player player) {
        return super.stillValid(player) && (resident == null || capacity == resident.getInventory().getContainerSize());
    }
}
