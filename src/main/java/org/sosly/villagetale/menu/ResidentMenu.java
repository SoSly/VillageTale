package org.sosly.villagetale.menu;

import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import org.sosly.villagetale.ModRegister;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.event.VillagerInteractionHandler;
import org.sosly.villagetale.helper.LedgerAccess;

public abstract class ResidentMenu extends AbstractContainerMenu {
    public static final ModRegister<MenuType<?>> TYPES = new ModRegister<>(BuiltInRegistries.MENU);
    public static final Supplier<MenuType<ConversationMenu>> TALK = TYPES.register("conversation", () -> MenuOpening.create(ConversationMenu::new));
    public static final Supplier<MenuType<ExchangeMenu>> EXCHANGE = TYPES.register("exchange", () -> MenuOpening.create(ExchangeMenu::new));
    public static final Supplier<MenuType<LessonMenu>> LESSON = TYPES.register("lesson", () -> MenuOpening.create(LessonMenu::new));
    protected final Villager resident;
    private final ResourceLocation profession;

    ResidentMenu(MenuType<?> type, int id, Villager resident) {
        super(type, id);
        this.resident = resident;
        this.profession = resident == null ? null : resident.getProfession().getID();
    }

    @Override
    public boolean stillValid(Player player) {
        if (!(player instanceof ServerPlayer server)) {
            return true;
        }
        return VillagerInteractionHandler.talkingTo(server, resident) && profession.equals(resident.getProfession().getID())
                && resident.getVillage().filter(id -> LedgerAccess.canConverse(server, id)).isPresent();
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player instanceof ServerPlayer server) {
            VillagerInteractionHandler.endConversation(server, resident.getId());
        }
    }
}
