package org.sosly.villagetale.gui;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.sosly.villagetale.menu.ExchangeMenu;

public final class ExchangeScreen extends ResidentItemsScreen<ExchangeMenu> {
    public ExchangeScreen(ExchangeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, menu.inventoryY(), menu.inventoryY() + 82);
    }
}
