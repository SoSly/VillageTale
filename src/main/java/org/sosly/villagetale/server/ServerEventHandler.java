package org.sosly.villagetale.server;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.sosly.villagetale.event.VillageMaintenanceHandler;
import org.sosly.villagetale.event.VillagerInteractionHandler;
import org.sosly.villagetale.helper.LedgerSession;

public final class ServerEventHandler {
    private ServerEventHandler() {}

    public static void onPlayerLogout(Player player) {
        LedgerSession.close(player.getUUID());
        VillagerInteractionHandler.onPlayerLogout(player);
    }

    public static void onServerTick(MinecraftServer server) {
        VillagerInteractionHandler.onServerTick(server);
        VillageMaintenanceHandler.onServerTick(server);
    }

    public static boolean surveying(Player player) {
        return !player.level().isClientSide && LedgerSession.surveying(player.getUUID());
    }

    public static InteractionResult interact(Player player, InteractionHand hand, Entity target) {
        if (surveying(player)) {
            return InteractionResult.CONSUME;
        }
        return VillagerInteractionHandler.onEntityInteract(player, hand, target);
    }
}
