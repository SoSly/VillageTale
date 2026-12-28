package org.sosly.villagetale.event;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.item.LedgerItem;
import org.sosly.villagetale.menu.ConversationMenu;
import org.sosly.villagetale.network.packets.clientbound.OpenVillagerConversionScreen;

@Mod.EventBusSubscriber(modid = VillageTale.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class VillagerInteractionHandler {
    private static final Map<UUID, Mob> CONVERSATIONS = new HashMap<>();

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        if (player.isSpectator()) {
            return;
        }
        if (event.getTarget() instanceof Villager resident) {
            if (event.getHand() != InteractionHand.MAIN_HAND) {
                return;
            }
            if (player instanceof ServerPlayer server) {
                interact(server, resident);
            }
        // CHECKSTYLE:OFF RegexpSingleline - both villager types share a name
        } else if (event.getTarget() instanceof net.minecraft.world.entity.npc.Villager vanilla
                && event.getItemStack().getItem() instanceof LedgerItem) {
        // CHECKSTYLE:ON
            if (player instanceof ServerPlayer server) {
                beginConversation(server, vanilla);
                OpenVillagerConversionScreen.send(server, vanilla.getId());
            }
        } else {
            return;
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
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

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        CONVERSATIONS.entrySet().removeIf(entry -> {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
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

    @SubscribeEvent
    public static void onPlayerLogout(PlayerLoggedOutEvent event) {
        CONVERSATIONS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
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
