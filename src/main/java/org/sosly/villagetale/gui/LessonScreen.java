package org.sosly.villagetale.gui;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.sosly.villagetale.menu.LessonMenu.Result;
import org.sosly.villagetale.menu.LessonMenu;
import org.sosly.villagetale.network.packets.serverbound.UpdateVillagerRecipes;

import static org.sosly.villagetale.gui.ConversationScreen.talk;
import static org.sosly.villagetale.menu.LessonMenu.RECIPE_Y;

public final class LessonScreen extends ResidentItemsScreen<LessonMenu> {
    private static final ResourceLocation CRAFTING = ResourceLocation.parse("textures/gui/container/crafting_table.png");
    private List<RecipeHolder<?>> matches = List.of();
    private int selected;
    private int revision = -1;
    private Button teach;
    private Button next;
    private Button previous;

    public LessonScreen(LessonMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 104, 212);
    }

    @Override
    protected void init() {
        super.init();
        teach = addRenderableWidget(Button.builder(talk("teach"), button -> demonstrate()).bounds(leftPos + 8, topPos + 184, 78, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> back()).bounds(leftPos + 90, topPos + 184, 78, 20).build());
        previous = arrow(96, -1);
        next = arrow(146, 1);
        containerTick();
    }

    private Button arrow(int x, int direction) {
        Component hint = talk(direction > 0 ? "next_recipe" : "previous_recipe");
        return addRenderableWidget(Button.builder(Component.literal(direction > 0 ? ">" : "<"), button -> {
            selected += direction;
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, LessonMenu.CHANGE_RECIPE);
            containerTick();
        }).bounds(leftPos + x, topPos + RECIPE_Y - 2, 16, 20).tooltip(Tooltip.create(hint)).createNarration(label -> hint.copy()).build());
    }

    private void demonstrate() {
        if (!matches.isEmpty()) {
            UpdateVillagerRecipes.send(menu.containerId, matches.get(selected).id(), true);
        }
    }

    @Override
    protected void containerTick() {
        if (revision != menu.revision()) {
            revision = menu.revision();
            selected = 0;
            matches = menu.matches(minecraft.level);
        }
        teach.active = !matches.isEmpty();
        previous.visible = next.visible = matches.size() > 1;
        previous.active = selected > 0;
        next.active = selected + 1 < matches.size();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int x, int y) {
        super.renderLabels(graphics, x, y);
        if (matches.size() <= 1) {
            graphics.blit(CRAFTING, 93, RECIPE_Y, 89, 35, 22, 16);
        }
        graphics.blit(CRAFTING, 116, RECIPE_Y - 5, 119, 30, 26, 26);
        ItemStack preview = matches.isEmpty() ? ItemStack.EMPTY : matches.get(selected).value().getResultItem(minecraft.level.registryAccess());
        if (!preview.isEmpty()) {
            graphics.renderItem(preview, 121, RECIPE_Y);
            graphics.renderItemDecorations(font, preview, 121, RECIPE_Y);
        }
        Result result = menu.response();
        if (result == Result.NONE && preview.isEmpty() && menu.hasIngredients()) {
            result = Result.INVALID;
        }
        if (result == Result.NONE) {
            return;
        }
        Component error = talk(result.name().toLowerCase(Locale.ROOT));
        graphics.pose().pushPose();
        graphics.pose().translate(8, 82, 0);
        graphics.pose().scale(Math.min(1F, 160F / Math.max(1, font.width(error))), 1, 1);
        graphics.drawString(font, error, 0, 0, 0x92251B, false);
        graphics.pose().popPose();
    }
}
