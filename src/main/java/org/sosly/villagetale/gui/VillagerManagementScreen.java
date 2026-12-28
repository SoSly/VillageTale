package org.sosly.villagetale.gui;

import java.util.UUID;
import net.minecraft.network.chat.Component;
import org.sosly.villagetale.client.VillageDataManager;
import org.sosly.villagetale.network.packets.serverbound.EndVillagerConversation;

public class VillagerManagementScreen extends LedgerScreen {
    private final int villagerEntityId;

    private final UUID villageId;

    public VillagerManagementScreen(int villagerEntityId, UUID villageId) {
        super(Component.translatable("villagetale.gui.villager_management.title"));
        this.villagerEntityId = villagerEntityId;
        this.villageId = villageId;
    }

    @Override
    public void tick() {
        if (!VillageDataManager.getInstance().canUse(minecraft.player, villageId)) {
            onClose();
            return;
        }
        super.tick();
    }

    @Override
    public void removed() {
        super.removed();
        if (minecraft != null && minecraft.getConnection() != null) {
            EndVillagerConversation.send(villagerEntityId);
        }
    }
}
