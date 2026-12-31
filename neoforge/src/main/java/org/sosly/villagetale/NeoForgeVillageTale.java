package org.sosly.villagetale;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.sosly.villagetale.block.BlockTypes;
import org.sosly.villagetale.capability.VillageAttachments;
import org.sosly.villagetale.command.VillageTaleCommand;
import org.sosly.villagetale.data.DatapackReloadHandler;
import org.sosly.villagetale.entity.EntityTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.event.BoundarySyncHandler;
import org.sosly.villagetale.event.VillageMaintenanceHandler;
import org.sosly.villagetale.event.VillagerActivityEvent;
import org.sosly.villagetale.event.VillagerInteractionHandler;
import org.sosly.villagetale.helper.LedgerSession;
import org.sosly.villagetale.item.ItemTypes;
import org.sosly.villagetale.network.PacketTransport;
import org.sosly.villagetale.server.ServerEventHandler;

@Mod(VillageTale.MOD_ID)
public final class NeoForgeVillageTale {
    public NeoForgeVillageTale(IEventBus bus) {
        VillageAttachments.register(bus);
        bus.addListener((RegisterEvent event) -> VillageTale.registries().forEach(entries -> entries.registerAll(event.getRegistry())));
        bus.addListener((EntityAttributeCreationEvent event) -> event.put(EntityTypes.VILLAGER.get(), Villager.createAttributes().build()));
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> VillageTale.setup(FMLPaths.CONFIGDIR.get(), ModList.get()::isLoaded)));
        bus.addListener(PacketTransport::register);
        bus.addListener(NeoForgeVillageTale::creativeTabs);
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((RegisterCommandsEvent event) -> VillageTaleCommand.register(event.getDispatcher()));
        game.addListener((AddReloadListenerEvent event) -> DatapackReloadHandler.register((id, listener) -> event.addListener(listener)));
        game.addListener((ServerTickEvent.Post event) -> ServerEventHandler.onServerTick(event.getServer()));
        game.addListener((ServerStartingEvent event) -> VillagerActivityEvent.startRecording());
        game.addListener((ServerStoppedEvent event) -> VillagerActivityEvent.stopRecording());
        game.addListener((ServerStoppedEvent event) -> VillagerInteractionHandler.onServerStopped());
        game.addListener((LevelTickEvent.Pre event) -> {
            if (event.getLevel() instanceof ServerLevel level) {
                VillageMaintenanceHandler.onLevelTick(level);
            }
        });
        game.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                LedgerSession.tick(player);
            }
        });
        game.addListener((PlayerEvent.PlayerLoggedInEvent event) -> sync(event));
        game.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> sync(event));
        game.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> ServerEventHandler.onPlayerLogout(event.getEntity()));
        game.addListener((EntityLeaveLevelEvent event) -> {
            if (event.getEntity() instanceof Villager villager) {
                villager.onUnload();
            }
        });
        game.addListener(NeoForgeVillageTale::interact);
        game.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            if (ServerEventHandler.surveying(event.getEntity())) {
                event.setCancellationResult(InteractionResult.CONSUME);
                event.setCanceled(true);
            }
        });
        game.addListener((PlayerInteractEvent.RightClickItem event) -> {
            if (ServerEventHandler.surveying(event.getEntity())) {
                event.setCancellationResult(InteractionResult.CONSUME);
                event.setCanceled(true);
            }
        });
        game.addListener((PlayerInteractEvent.LeftClickBlock event) -> {
            if (ServerEventHandler.surveying(event.getEntity())) {
                event.setCanceled(true);
            }
        });
        game.addListener((PlayerInteractEvent.EntityInteractSpecific event) -> {
            if (ServerEventHandler.surveying(event.getEntity())) {
                event.setCancellationResult(InteractionResult.CONSUME);
                event.setCanceled(true);
            }
        });
    }

    private static void sync(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BoundarySyncHandler.syncBoundariesToPlayer(player);
        }
    }

    private static void interact(PlayerInteractEvent.EntityInteract event) {
        InteractionResult result = ServerEventHandler.interact(event.getEntity(), event.getHand(), event.getTarget());
        if (result != InteractionResult.PASS) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }

    private static void creativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(BlockTypes.TOWNHALL.get());
        }
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ItemTypes.LEDGER.get());
        }
    }
}
