package org.sosly.villagetale.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.sosly.villagetale.helper.I18nHelper;
import org.sosly.villagetale.network.packets.serverbound.ConvertVillager;
import org.sosly.villagetale.network.packets.serverbound.EndVillagerConversation;

@OnlyIn(Dist.CLIENT)
public class VillagerConversionScreen extends Screen {
    private final int villagerEntityId;

    public VillagerConversionScreen(int villagerEntityId) {
        super(Component.translatable("villagetale.gui.conversion.title"));
        this.villagerEntityId = villagerEntityId;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        Entity target = minecraft.level.getEntity(villagerEntityId);
        if (target == null || !target.isAlive() || minecraft.player.distanceToSqr(target) > 64) {
            onClose();
        }
    }

    @Override
    public void removed() {
        super.removed();
        if (minecraft.getConnection() != null) {
            EndVillagerConversation.send(villagerEntityId);
        }
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.translatable("villagetale.gui.conversion.commit"), button -> {
            ConvertVillager.send(villagerEntityId);
            onClose();
        }).bounds(width / 2 - 88, height / 2 + 12, 64, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("villagetale.gui.conversion.cancel"), button -> onClose())
                .bounds(width / 2 + 24, height / 2 + 12, 64, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int x, int y, float partialTick) {
        Component message = I18nHelper.translate("villagetale.gui.conversion.message", ConvertVillager.EMERALD_COST, Items.EMERALD.getDescription().getString());
        ConversationScreen.speech(graphics, font, width, height, message);
        super.render(graphics, x, y, partialTick);
    }
}
