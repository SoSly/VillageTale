package org.sosly.villagetale.event;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.item.LedgerItem;
import org.sosly.villagetale.menu.ConversationMenu;
import org.sosly.villagetale.network.packets.clientbound.OpenVillagerConversionScreen;

public class VillagerInteractionHandler {
    private static final Map<UUID, Mob> CONVERSATIONS = new HashMap<>();

    public static InteractionResult onEntityInteract(Player player, InteractionHand hand, Entity target) {
        if (player.isSpectator()) {
            return InteractionResult.PASS;
        }
        if (target instanceof Villager resident) {
            if (hand != InteractionHand.MAIN_HAND) {
                return InteractionResult.PASS;
            }
            if (player instanceof ServerPlayer server) {
                interact(server, resident);
            }
        // CHECKSTYLE:OFF RegexpSingleline - both villager types share a name
        } else if (target instanceof net.minecraft.world.entity.npc.Villager vanilla
                && player.getItemInHand(hand).getItem() instanceof LedgerItem) {
        // CHECKSTYLE:ON
            if (player instanceof ServerPlayer server) {
                beginConversation(server, vanilla);
                OpenVillagerConversionScreen.send(server, vanilla.getId());
            }
        } else {
            return InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    private static void interact(ServerPlayer player, Villager resident) {
        if (player.getMainHandItem().getItem() instanceof LedgerItem || player.getOffhandItem().getItem() instanceof LedgerItem) {
            LedgerItem.openRecord(player, resident);
            return;
        }
        if (resident.getVillage().filter(id -> LedgerAccess.canConverse(player, id)).isEmpty()) {
            player.sendSystemMessage(Component.translatable("villagetale.ledger.denied"));
            return;
        }
        ConversationMenu.greet(player, resident);
    }

    public static void onServerTick(MinecraftServer server) {
        CONVERSATIONS.entrySet().removeIf(entry -> {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            Mob villager = entry.getValue();
            if (player == null || !inReach(player, villager)) {
                return true;
            }
            facePlayer(player, villager);
            return false;
        });
    }

    public static boolean inReach(ServerPlayer player, Mob villager) {
        return player.isAlive() && !player.isSpectator() && villager.isAlive()
                && player.serverLevel().getEntity(villager.getId()) == villager && player.distanceToSqr(villager) <= 64;
    }

    public static void onPlayerLogout(Player player) {
        CONVERSATIONS.remove(player.getUUID());
    }

    public static void onServerStopped() {
        CONVERSATIONS.clear();
    }

    public static boolean paused(Mob villager) {
        return !CONVERSATIONS.isEmpty() && CONVERSATIONS.containsValue(villager);
    }

    public static boolean talkingTo(ServerPlayer player, Mob villager) {
        return CONVERSATIONS.get(player.getUUID()) == villager && inReach(player, villager);
    }

    public static void beginConversation(ServerPlayer player, Mob villager) {
        facePlayer(player, villager);
        CONVERSATIONS.put(player.getUUID(), villager);
    }

    private static void facePlayer(ServerPlayer player, Mob villager) {
        villager.getNavigation().stop();
        villager.setZza(0);
        villager.setXxa(0);
        villager.lookAt(player, 180.0F, 180.0F);
        villager.setYHeadRot(villager.getYRot());
        villager.setYBodyRot(villager.getYRot());
    }

    public static void endConversation(ServerPlayer player, int villagerId) {
        Mob target = CONVERSATIONS.get(player.getUUID());
        if (target != null && target.getId() == villagerId) {
            CONVERSATIONS.remove(player.getUUID());
        }
    }
}
