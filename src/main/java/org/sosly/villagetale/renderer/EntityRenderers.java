package org.sosly.villagetale.renderer;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.block.BlockTypes;
import org.sosly.villagetale.entity.EntityTypes;
import org.sosly.villagetale.renderer.entity.FishingBobberRenderer;
import org.sosly.villagetale.renderer.entity.VillagerRenderer;
import org.sosly.villagetale.renderer.model.VillagerModel;

@Mod.EventBusSubscriber(modid = VillageTale.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class EntityRenderers {

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BlockTypes.TOWNHALL_ENTITY.get(), TownHallRenderer::new);
        event.registerEntityRenderer(EntityTypes.VILLAGER.get(), VillagerRenderer::new);
        event.registerEntityRenderer(EntityTypes.FISHING_BOBBER.get(), FishingBobberRenderer::new);
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(VillagerModel.LAYER_LOCATION, VillagerModel::createBodyLayer);
    }
}
