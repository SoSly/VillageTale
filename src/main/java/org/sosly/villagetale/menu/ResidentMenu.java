package org.sosly.villagetale.menu;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.event.VillagerInteractionHandler;
import org.sosly.villagetale.helper.LedgerAccess;

public abstract class ResidentMenu extends AbstractContainerMenu {
    public static final DeferredRegister<MenuType<?>> TYPES = DeferredRegister.create(ForgeRegistries.MENU_TYPES, VillageTale.MOD_ID);
    public static final RegistryObject<MenuType<ConversationMenu>> TALK = TYPES.register("conversation", () -> IForgeMenuType.create(ConversationMenu::new));
    public static final RegistryObject<MenuType<ExchangeMenu>> EXCHANGE = TYPES.register("exchange", () -> IForgeMenuType.create(ExchangeMenu::new));
    public static final RegistryObject<MenuType<LessonMenu>> LESSON = TYPES.register("lesson", () -> IForgeMenuType.create(LessonMenu::new));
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
