package org.sosly.villagetale.network.packets.serverbound;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.event.VillagerInteractionHandler;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.NetworkHandler;
import org.sosly.villagetale.network.ServerPacketHandler;

public class EndVillagerConversation extends BasePacket {
    private final int villagerEntityId;

    private EndVillagerConversation(int villagerEntityId) {
        this.villagerEntityId = villagerEntityId;
    }

    public static void send(int villagerEntityId) {
        NetworkHandler.CHANNEL.sendToServer(new EndVillagerConversation(villagerEntityId));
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

    public static void handle(EndVillagerConversation msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        if (!ServerPacketHandler.validateBasics(msg, context)) {
            return;
        }

        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                VillagerInteractionHandler.endConversation(player, msg.villagerEntityId);
            }
        });
    }
}
