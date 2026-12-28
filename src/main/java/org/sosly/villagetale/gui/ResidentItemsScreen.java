package org.sosly.villagetale.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.sosly.villagetale.menu.ItemMenu;

abstract class ResidentItemsScreen<T extends ItemMenu> extends AbstractContainerScreen<T> {
    private static final ResourceLocation CHEST = new ResourceLocation("textures/gui/container/generic_54.png");

    ResidentItemsScreen(T menu, Inventory inventory, Component title, int inventoryY, int height) {
        super(menu, inventory, title);
        imageHeight = height;
        inventoryLabelY = inventoryY - 11;
    }

    final void back() {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ItemMenu.BACK);
    }

    @Override
    public void render(GuiGraphics graphics, int x, int y, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, x, y, partialTick);
        renderTooltip(graphics, x, y);
        if (font.width(title) > imageWidth - 16 && isHovering(8, titleLabelY, imageWidth - 16, 10, x, y)) {
            graphics.renderTooltip(font, title, x, y);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int x, int y) {
        String name = title.getString();
        if (font.width(name) > imageWidth - 16) {
            name = font.plainSubstrByWidth(name, imageWidth - 16 - font.width("...")) + "...";
        }
        graphics.drawString(font, name, titleLabelX, titleLabelY, 0x404040, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x404040, false);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int x, int y) {
        graphics.blitNineSliced(CHEST, leftPos, topPos, imageWidth, imageHeight, 7, 176, 222, 0, 0);
        graphics.fill(leftPos + 7, topPos + 7, leftPos + imageWidth - 7, topPos + imageHeight - 7, 0xFFC6C6C6);
        for (Slot slot : menu.slots) {
            graphics.blit(CHEST, leftPos + slot.x - 1, topPos + slot.y - 1, 7, 17, 18, 18);
        }
    }
}
