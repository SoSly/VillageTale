package org.sosly.villagetale.menu;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.sosly.villagetale.entity.Villager;

public abstract class ItemMenu extends ResidentMenu {
    public static final int BACK = 0;
    private int playerStart;

    ItemMenu(MenuType<?> type, int id, Villager resident) {
        super(type, id, resident);
    }

    final void addPlayerInventory(Inventory inventory, int y) {
        playerStart = slots.size();
        for (int i = 0; i < 27; i++) {
            addSlot(new Slot(inventory, i + 9, 8 + i % 9 * 18, y + i / 9 * 18));
        }
        for (int i = 0; i < 9; i++) {
            addSlot(new Slot(inventory, i, 8 + i * 18, y + 58));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = getSlot(index);
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < playerStart ? moveItemStackTo(stack, playerStart, slots.size(), true)
                : moveItemStackTo(stack, 0, playerStart, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button != BACK || !(player instanceof ServerPlayer server)) {
            return false;
        }
        ConversationMenu.open(server, resident, Component.translatable("villagetale.talk.more"));
        return true;
    }
}
