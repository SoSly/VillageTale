package org.sosly.villagetale;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.gui.screens.MenuScreens;
import org.sosly.villagetale.client.ClientEventHandler;
import org.sosly.villagetale.client.ZoneSurveyOverlay;
import org.sosly.villagetale.entity.EntityTypes;
import org.sosly.villagetale.gui.ConversationScreen;
import org.sosly.villagetale.gui.ExchangeScreen;
import org.sosly.villagetale.gui.LessonScreen;
import org.sosly.villagetale.menu.ResidentMenu;
import org.sosly.villagetale.network.PacketTransport;
import org.sosly.villagetale.renderer.debug.BoundaryRenderer;
import org.sosly.villagetale.renderer.entity.FishingBobberRenderer;
import org.sosly.villagetale.renderer.entity.VillagerRenderer;
import org.sosly.villagetale.renderer.model.VillagerModel;

public final class FabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        PacketTransport.registerClient();
        EntityRendererRegistry.register(EntityTypes.VILLAGER.get(), VillagerRenderer::new);
        EntityRendererRegistry.register(EntityTypes.FISHING_BOBBER.get(), FishingBobberRenderer::new);
        EntityModelLayerRegistry.registerModelLayer(VillagerModel.LAYER_LOCATION, VillagerModel::createBodyLayer);
        MenuScreens.register(ResidentMenu.TALK.get(), ConversationScreen::new);
        MenuScreens.register(ResidentMenu.EXCHANGE.get(), ExchangeScreen::new);
        MenuScreens.register(ResidentMenu.LESSON.get(), LessonScreen::new);
        ClientTickEvents.END_CLIENT_TICK.register(client -> ClientEventHandler.onClientTick());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientEventHandler.onClientDisconnect());
        HudRenderCallback.EVENT.register((graphics, delta) -> ZoneSurveyOverlay.render(graphics));
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> BoundaryRenderer.onRenderLevel(context.matrixStack(), context.camera()));
    }
}
