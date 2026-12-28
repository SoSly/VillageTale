package org.sosly.villagetale.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.sosly.villagetale.menu.ExchangeMenu;

final class ExchangeScreen extends ResidentItemsScreen<ExchangeMenu> {
    ExchangeScreen(ExchangeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, menu.inventoryY(), menu.inventoryY() + 121);
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> back())
                .bounds(leftPos + 8, topPos + imageHeight - 28, 160, 20).build());
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int x, int y) {
        super.renderLabels(graphics, x, y);
        graphics.drawString(font, ConversationScreen.talk("move"), 8, imageHeight - 41, 0x404040, false);
    }
}
