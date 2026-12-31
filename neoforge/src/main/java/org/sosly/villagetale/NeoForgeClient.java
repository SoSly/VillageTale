package org.sosly.villagetale;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.sosly.villagetale.client.ClientEventHandler;
import org.sosly.villagetale.client.ZoneSurveyOverlay;
import org.sosly.villagetale.entity.EntityTypes;
import org.sosly.villagetale.gui.ConversationScreen;
import org.sosly.villagetale.gui.ExchangeScreen;
import org.sosly.villagetale.gui.LessonScreen;
import org.sosly.villagetale.menu.ResidentMenu;
import org.sosly.villagetale.renderer.debug.BoundaryRenderer;
import org.sosly.villagetale.renderer.entity.FishingBobberRenderer;
import org.sosly.villagetale.renderer.entity.VillagerRenderer;
import org.sosly.villagetale.renderer.model.VillagerModel;

@Mod(value = VillageTale.MOD_ID, dist = Dist.CLIENT)
public final class NeoForgeClient {
    public NeoForgeClient(IEventBus bus) {
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerEntityRenderer(EntityTypes.VILLAGER.get(), VillagerRenderer::new);
            event.registerEntityRenderer(EntityTypes.FISHING_BOBBER.get(), FishingBobberRenderer::new);
        });
        bus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) ->
                event.registerLayerDefinition(VillagerModel.LAYER_LOCATION, VillagerModel::createBodyLayer));
        bus.addListener((RegisterMenuScreensEvent event) -> {
            event.register(ResidentMenu.TALK.get(), ConversationScreen::new);
            event.register(ResidentMenu.EXCHANGE.get(), ExchangeScreen::new);
            event.register(ResidentMenu.LESSON.get(), LessonScreen::new);
        });
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((ClientTickEvent.Post event) -> ClientEventHandler.onClientTick());
        game.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> ClientEventHandler.onClientDisconnect());
        game.addListener((RenderGuiEvent.Post event) -> ZoneSurveyOverlay.render(event.getGuiGraphics()));
        game.addListener((RenderLevelStageEvent event) -> {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
                BoundaryRenderer.onRenderLevel(event.getPoseStack(), event.getCamera());
            }
        });
        game.addListener((InputEvent.MouseScrollingEvent event) -> {
            if (ClientEventHandler.onZoneScroll(event.getScrollDeltaY())) {
                event.setCanceled(true);
            }
        });
        game.addListener((InputEvent.InteractionKeyMappingTriggered event) -> {
            if (ClientEventHandler.onZoneSelection(event.isUseItem(), event.getHand(), event.getKeyMapping())) {
                event.setCanceled(true);
            }
        });
    }
}
