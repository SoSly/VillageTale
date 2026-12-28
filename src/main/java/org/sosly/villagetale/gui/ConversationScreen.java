package org.sosly.villagetale.gui;

import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.client.ClientDataManager;
import org.sosly.villagetale.client.ClientDataManager.RecipeState;
import org.sosly.villagetale.menu.ConversationMenu;
import org.sosly.villagetale.menu.ResidentMenu;
import org.sosly.villagetale.network.packets.serverbound.UpdateVillagerRecipes;

@Mod.EventBusSubscriber(modid = VillageTale.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ConversationScreen extends AbstractContainerScreen<ConversationMenu> {
    private Supplier<Component> message;
    private Runnable view = this::choices;
    private RecipeState known;
    private int page;

    @SubscribeEvent
    public static void register(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(ResidentMenu.TALK.get(), ConversationScreen::new);
            MenuScreens.register(ResidentMenu.EXCHANGE.get(), ExchangeScreen::new);
            MenuScreens.register(ResidentMenu.LESSON.get(), LessonScreen::new);
        });
    }

    private ConversationScreen(ConversationMenu menu, Inventory inventory, Component greeting) {
        super(menu, inventory, greeting);
        message = () -> greeting;
    }

    @Override
    protected void init() {
        super.init();
        view.run();
    }

    private void reset() {
        setFocused(null);
        clearWidgets();
        known = null;
    }

    private void choices() {
        reset();
        view = this::choices;
        choice(0, talk("ask_feeling"), () -> message = menu::feeling);
        choice(1, talk("ask_about"), () -> message = menu::about);
        int next = 2;
        if (menu.teaching()) {
            choice(next++, talk("ask_known"), () -> recipes(0));
            choice(next++, talk("ask_teach"), this::stations);
        }
        choice(next++, talk("inventory"), () -> select(ConversationMenu.INVENTORY));
        choice(next, talk("goodbye"), this::onClose);
    }

    private void back() {
        message = () -> talk("more");
        choices();
    }

    private void select(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    private void stations() {
        reset();
        view = this::stations;
        message = () -> talk(menu.stations().isEmpty() ? "unavailable" : "station");
        for (int i = 0; i < menu.stations().size(); i++) {
            int button = i + 1;
            choice(i, menu.stations().get(i).block().getName(), () -> select(button));
        }
        choice(menu.stations().size(), talk("cancel"), this::back);
    }

    private void recipes(int requested) {
        reset();
        known = ClientDataManager.getCachedRecipeState(menu.entityId());
        if (known == null) {
            back();
            return;
        }
        view = () -> recipes(page);
        List<ResourceLocation> recipes = known.recipes().stream().sorted(Comparator.comparing(id -> recipeName(id).getString())).toList();
        Component countLabel = talk("recipes", recipes.size(), known.capacity());
        message = () -> countLabel;
        int perPage = Math.max(1, (height / 2 - 46) / 24);
        page = Math.min(requested, Math.max(0, recipes.size() - 1) / perPage);
        int first = page * perPage;
        int count = Math.min(perPage, recipes.size() - first);
        int w = Math.min(200, width - 16);
        int x = (width - w) / 2;
        int y = height / 2 - 4;
        for (int i = 0; i < count; i++) {
            ResourceLocation id = recipes.get(first + i);
            Button button = addRenderableWidget(Button.builder(recipeName(id), ignored -> confirm(id)).bounds(x, y, w, 20).build());
            button.setTooltip(Tooltip.create(Component.literal(id.toString())));
            y += 24;
        }
        if (recipes.size() > perPage) {
            arrow(x, y, false, () -> recipes(page - 1)).active = page > 0;
            arrow(x + w - 22, y, true, () -> recipes(page + 1)).active = first + count < recipes.size();
            x += 26;
            w -= 52;
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> back()).bounds(x, y, w, 20).build());
    }

    private Button arrow(int x, int y, boolean forward, Runnable action) {
        Component hint = Component.translatable(forward ? "villagetale.ledger.next" : "villagetale.ledger.previous");
        return addRenderableWidget(Button.builder(Component.literal(forward ? ">" : "<"), b -> action.run())
                .bounds(x, y, 22, 20).tooltip(Tooltip.create(hint)).createNarration(label -> hint.copy()).build());
    }

    private Component recipeName(ResourceLocation id) {
        return minecraft.level.getRecipeManager().byKey(id).map(recipe -> recipe.getResultItem(minecraft.level.registryAccess()).getHoverName())
                .orElseGet(() -> Component.literal(id.toString()));
    }

    private void confirm(ResourceLocation recipe) {
        reset();
        view = () -> confirm(recipe);
        message = () -> talk("confirm", recipeName(recipe));
        choice(0, talk("forget"), () -> {
            UpdateVillagerRecipes.send(menu.containerId, recipe, false);
            recipes(page);
        });
        choice(1, talk("keep"), () -> recipes(page));
    }

    @Override
    protected void containerTick() {
        if (known != null && known != ClientDataManager.getCachedRecipeState(menu.entityId())) {
            recipes(page);
        }
    }

    private void choice(int index, Component label, Runnable action) {
        int w = Math.min(158, (width - 20) / 2);
        int left = width / 2 + (index % 2 == 0 ? -w - 6 : 6);
        addRenderableWidget(Button.builder(label, button -> action.run()).bounds(left, height / 2 + 12 + index / 2 * 25, w, 20).build());
    }

    static Component talk(String key, Object... args) {
        return Component.translatable("villagetale.talk." + key, args);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int x, int y) {
        speech(graphics, font, width, height, message.get());
    }

    static void speech(GuiGraphics graphics, Font font, int width, int height, Component message) {
        var lines = font.split(message, Math.min(230, width - 16));
        int y = Math.min(height / 3 - lines.size() * 6, height / 2 - lines.size() * 12);
        for (var line : lines) {
            graphics.drawCenteredString(font, line, width / 2, y, 0xFFFFFF);
            y += 12;
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int x, int y) {}
}
