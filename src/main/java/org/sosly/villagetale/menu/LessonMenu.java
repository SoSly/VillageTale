package org.sosly.villagetale.menu;

import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.sosly.villagetale.data.RecipeKnowledge;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.event.VillagerInteractionHandler;

public final class LessonMenu extends ItemMenu {
    public static final int CHANGE_RECIPE = 1;
    public static final int RECIPE_Y = 45;
    public enum Result { NONE, INVALID, RESTRICTED, KNOWN, FULL, LEARNED }

    private final LessonStation station;
    private final CraftingContainer inputs;
    private final DataSlot response = DataSlot.standalone();
    private int revision;

    static void open(ServerPlayer player, Villager resident, LessonStation station) {
        MenuOpening.open(player, new SimpleMenuProvider((id, inventory, user) ->
                new LessonMenu(id, inventory, resident, station), station.block().getName()), station::write);
        VillagerInteractionHandler.beginConversation(player, resident);
    }

    LessonMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, null, LessonStation.read(buffer));
    }

    private LessonMenu(int id, Inventory inventory, Villager resident, LessonStation station) {
        super(LESSON.get(), id, resident);
        this.station = station;
        int width = station.type() == RecipeType.CRAFTING || station.type() == RecipeType.SMITHING ? 3 : 1;
        int height = station.type() == RecipeType.CRAFTING ? 3 : 1;
        inputs = new TransientCraftingContainer(this, width, height);
        for (int i = 0; i < inputs.getContainerSize(); i++) {
            addSlot(new Slot(inputs, i, 53 + (i % width - width / 2) * 18, RECIPE_Y + (i / width - height / 2) * 18));
        }
        addPlayerInventory(inventory, 104);
        addDataSlot(response);
    }

    public Result response() {
        return Result.values()[response.get()];
    }

    public int revision() {
        return revision;
    }

    public List<RecipeHolder<?>> matches(Level level) {
        return station.matches(level, inputs);
    }

    public boolean hasIngredients() {
        return !inputs.isEmpty();
    }

    @Override
    public void slotsChanged(Container container) {
        revision++;
        response.set(Result.NONE.ordinal());
        super.slotsChanged(container);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button == CHANGE_RECIPE) {
            response.set(Result.NONE.ordinal());
            return true;
        }
        return super.clickMenuButton(player, button);
    }

    public void teach(ServerPlayer player, ResourceLocation id) {
        Result result = demonstrate(player.serverLevel(), resident, station, inputs, id);
        if (result != Result.LEARNED) {
            response.set(result.ordinal());
            return;
        }
        ConversationMenu.open(player, resident, Component.translatable("villagetale.talk.learned"));
    }

    static Result demonstrate(ServerLevel level, Villager resident, LessonStation station, CraftingContainer inputs, ResourceLocation id) {
        Recipe<?> recipe = station.matches(level, inputs).stream().filter(candidate -> candidate.id().equals(id)).map(RecipeHolder::value).findFirst().orElse(null);
        if (recipe == null) {
            return Result.INVALID;
        }
        if (!station.accepts(level, resident.getProfession(), recipe)) {
            return Result.RESTRICTED;
        }
        RecipeKnowledge knowledge = resident.getRecipeKnowledge();
        if (knowledge.knows(level, id)) {
            return Result.KNOWN;
        }
        if (knowledge.known().size() >= knowledge.getRecipeCapacity()) {
            return Result.FULL;
        }
        return knowledge.learn(level, id) ? Result.LEARNED : Result.INVALID;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player instanceof ServerPlayer) {
            clearContainer(player, inputs);
        }
    }
}
