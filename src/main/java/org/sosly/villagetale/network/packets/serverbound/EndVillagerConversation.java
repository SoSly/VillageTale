package org.sosly.villagetale.network.packets.serverbound;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.event.VillagerInteractionHandler;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.PacketTransport;

public class EndVillagerConversation extends BasePacket {
    public static final Type<EndVillagerConversation> TYPE = packetType("end_villager_conversation");

    @Override
    public Type<EndVillagerConversation> type() {
        return TYPE;
    }

    private final int villagerEntityId;

    private EndVillagerConversation(int villagerEntityId) {
        this.villagerEntityId = villagerEntityId;
        messageIsValid = villagerEntityId != -1;
    }

    public static void send(int villagerEntityId) {
        PacketTransport.sendToServer(new EndVillagerConversation(villagerEntityId));
    }

    public static void encode(EndVillagerConversation msg, FriendlyByteBuf buffer) {
        buffer.writeInt(msg.villagerEntityId);
    }

    public static EndVillagerConversation decode(FriendlyByteBuf buffer) {
        try {
            EndVillagerConversation msg = new EndVillagerConversation(buffer.readInt());
            msg.messageIsValid = true;
            return msg;
        } catch (IndexOutOfBoundsException err) {
            VillageTale.LOGGER.error("Exception while reading EndVillagerConversation: {}", err.toString());
            return new EndVillagerConversation(-1);
        }
    }

    public static void handle(EndVillagerConversation msg, ServerPlayer player) {
        if (!msg.isMessageValid()) {
            return;
        }
        if (player != null) {
            VillagerInteractionHandler.endConversation(player, msg.villagerEntityId);
        }
    }
}
