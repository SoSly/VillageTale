package org.sosly.villagetale.gui;

import net.minecraft.network.chat.Component;
import org.sosly.villagetale.network.packets.serverbound.EndVillagerConversation;

public class VillagerManagementScreen extends LedgerScreen {
    private final int villagerEntityId;

    public VillagerManagementScreen(int villagerEntityId) {
        super(Component.translatable("villagetale.gui.villager_management.title"));
        this.villagerEntityId = villagerEntityId;
    }

    @Override
    public void removed() {
        super.removed();
        if (minecraft != null && minecraft.getConnection() != null) {
            EndVillagerConversation.send(villagerEntityId);
        }
    }
}
