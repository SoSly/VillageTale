package org.sosly.villagetale.network.packets.clientbound;

import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.client.ClientDataManager;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.PacketTransport;


public class VillagerProfessionSync extends BasePacket {
    public static final Type<VillagerProfessionSync> TYPE = packetType("villager_profession_sync");

    @Override
    public Type<VillagerProfessionSync> type() {
        return TYPE;
    }

    private final int entityId;
    private final ResourceLocation professionId;

    private VillagerProfessionSync(int entityId, ResourceLocation professionId) {
        this.entityId = entityId;
        this.professionId = professionId;
    }

    public static void sendToPlayer(Villager villager, ServerPlayer player) {
        ResourceLocation professionId = villager.getProfession().getID();
        VillagerProfessionSync packet = new VillagerProfessionSync(villager.getId(), professionId);
        PacketTransport.send(player, packet);
    }

    public static void sendToNearbyPlayers(Villager villager) {
        ResourceLocation professionId = villager.getProfession().getID();
        VillagerProfessionSync packet = new VillagerProfessionSync(villager.getId(), professionId);
        PacketTransport.tracking(villager, packet);
    }

    public static void encode(VillagerProfessionSync msg, FriendlyByteBuf buffer) {
        buffer.writeVarInt(msg.entityId);
        buffer.writeResourceLocation(msg.professionId);
    }

    public static VillagerProfessionSync decode(FriendlyByteBuf buffer) {
        VillagerProfessionSync msg;

        try {
            int entityId = buffer.readVarInt();
            ResourceLocation professionId = buffer.readResourceLocation();
            msg = new VillagerProfessionSync(entityId, professionId);
        } catch (IndexOutOfBoundsException | IllegalArgumentException err) {
            VillageTale.LOGGER.error("Exception while reading VillagerProfessionSync: {}", err.toString());
            return null;
        }

        msg.messageIsValid = true;
        return msg;
    }

    public static void handle(VillagerProfessionSync msg) {
        if (msg.isMessageValid()) {
            Client.handle(msg);
        }
    }

    private static class Client {
        private static void handle(VillagerProfessionSync msg) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return;
            }

            Entity entity = mc.level.getEntity(msg.entityId);
            if (entity != null) {
                ClientDataManager.cacheProfession(msg.entityId, msg.professionId);
            }
        }
    }

    public int getEntityId() {
        return entityId;
    }

    public ResourceLocation getProfessionId() {
        return professionId;
    }
}
