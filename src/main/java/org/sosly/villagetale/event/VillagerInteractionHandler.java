package org.sosly.villagetale.event;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.item.LedgerItem;
import org.sosly.villagetale.network.packets.clientbound.OpenVillagerConversionScreen;

@Mod.EventBusSubscriber(modid = VillageTale.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class VillagerInteractionHandler {
    private static final Map<UUID, Conversation> CONVERSATIONS = new HashMap<>();

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Villager villager)) {
            return;
        }

        Player player = event.getEntity();
        InteractionHand hand = event.getHand();
        ItemStack stack = player.getItemInHand(hand);

        if (!(stack.getItem() instanceof LedgerItem)) {
            return;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            beginConversation(serverPlayer, villager);
            OpenVillagerConversionScreen.send(serverPlayer, villager.getId());
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        CONVERSATIONS.entrySet().removeIf(entry -> {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
            Conversation conversation = entry.getValue();
            if (player == null || !player.isAlive() || !conversation.dimension().equals(player.serverLevel().dimension())) {
                return true;
            }

            Entity entity = player.serverLevel().getEntity(conversation.villagerId());
            if (!(entity instanceof Mob villager) || !villager.isAlive()) {
                return true;
            }

            villager.getNavigation().stop();
            return false;
        });
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerLoggedOutEvent event) {
        CONVERSATIONS.remove(event.getEntity().getUUID());
    }

    public static void beginConversation(ServerPlayer player, Mob villager) {
        villager.getNavigation().stop();
        villager.lookAt(player, 180.0F, 180.0F);
        CONVERSATIONS.put(player.getUUID(), new Conversation(player.serverLevel().dimension(), villager.getId()));
    }

    public static void endConversation(ServerPlayer player, int villagerId) {
        CONVERSATIONS.remove(player.getUUID(), new Conversation(player.serverLevel().dimension(), villagerId));
    }

    private record Conversation(ResourceKey<Level> dimension, int villagerId) { }
}
