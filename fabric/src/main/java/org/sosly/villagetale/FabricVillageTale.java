package org.sosly.villagetale;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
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
import org.sosly.villagetale.item.LedgerItem;
import org.sosly.villagetale.network.PacketTransport;
import org.sosly.villagetale.server.ServerEventHandler;

public final class FabricVillageTale implements ModInitializer {
    @Override
    public void onInitialize() {
        VillageAttachments.register();
        VillageTale.registries().forEach(ModRegister::registerAll);
        FabricDefaultAttributeRegistry.register(EntityTypes.VILLAGER.get(), Villager.createAttributes());
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.accept(BlockTypes.TOWNHALL.get()));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> entries.accept(ItemTypes.LEDGER.get()));
        VillageTale.setup(FabricLoader.getInstance().getConfigDir(), FabricLoader.getInstance()::isModLoaded);
        PacketTransport.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> VillageTaleCommand.register(dispatcher));
        ResourceManagerHelper resources = ResourceManagerHelper.get(PackType.SERVER_DATA);
        DatapackReloadHandler.register((id, listener) -> resources.registerReloadListener(new ReloadListener(id, listener)));
        ServerTickEvents.START_WORLD_TICK.register(VillageMaintenanceHandler::onLevelTick);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            server.getPlayerList().getPlayers().forEach(LedgerSession::tick);
            ServerEventHandler.onServerTick(server);
        });
        ServerLifecycleEvents.SERVER_STARTING.register(server -> VillagerActivityEvent.startRecording());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> VillagerActivityEvent.stopRecording());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> VillagerInteractionHandler.onServerStopped());
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> BoundarySyncHandler.syncBoundariesToPlayer(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ServerEventHandler.onPlayerLogout(handler.player));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, from, to) -> BoundarySyncHandler.syncBoundariesToPlayer(player));
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (entity instanceof Villager villager) {
                villager.onUnload();
            }
        });
        registerInteractions();
    }

    private static void registerInteractions() {
        UseEntityCallback.EVENT.register((player, level, hand, target, hit) -> ServerEventHandler.interact(player, hand, target));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (ServerEventHandler.surveying(player)) {
                return InteractionResult.CONSUME;
            }
            ItemStack stack = player.getItemInHand(hand);
            if (!player.isSpectator() && stack.getItem() instanceof LedgerItem ledger) {
                return ledger.onItemUseFirst(stack, new UseOnContext(player, hand, hit));
            }
            return InteractionResult.PASS;
        });
        AttackBlockCallback.EVENT.register((player, level, hand, pos, face) ->
                ServerEventHandler.surveying(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseItemCallback.EVENT.register((player, level, hand) -> ServerEventHandler.surveying(player)
                ? InteractionResultHolder.consume(player.getItemInHand(hand)) : InteractionResultHolder.pass(player.getItemInHand(hand)));
    }

    private record ReloadListener(ResourceLocation getFabricId, PreparableReloadListener delegate) implements IdentifiableResourceReloadListener {
        @Override
        public CompletableFuture<Void> reload(PreparationBarrier barrier, ResourceManager manager, ProfilerFiller preparations,
                                              ProfilerFiller reload, Executor background, Executor game) {
            return delegate.reload(barrier, manager, preparations, reload, background, game);
        }
    }
}
