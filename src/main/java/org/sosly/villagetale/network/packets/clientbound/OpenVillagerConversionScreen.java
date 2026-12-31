package org.sosly.villagetale.network.packets.clientbound;

import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.gui.VillagerConversionScreen;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.PacketTransport;


public class OpenVillagerConversionScreen extends BasePacket {
    public static final Type<OpenVillagerConversionScreen> TYPE = packetType("open_villager_conversion_screen");

    @Override
    public Type<OpenVillagerConversionScreen> type() {
        return TYPE;
    }

    private final int villagerEntityId;

    private OpenVillagerConversionScreen(int villagerEntityId) {
        this.villagerEntityId = villagerEntityId;
    }

    public static void send(ServerPlayer player, int villagerEntityId) {
        OpenVillagerConversionScreen packet = new OpenVillagerConversionScreen(villagerEntityId);
        PacketTransport.send(player, packet);
    }

    public static void encode(OpenVillagerConversionScreen msg, FriendlyByteBuf buffer) {
        buffer.writeInt(msg.villagerEntityId);
    }

    public static OpenVillagerConversionScreen decode(FriendlyByteBuf buffer) {
        OpenVillagerConversionScreen msg;

        try {
            int villagerEntityId = buffer.readInt();
            msg = new OpenVillagerConversionScreen(villagerEntityId);
        } catch (IndexOutOfBoundsException | IllegalArgumentException err) {
            VillageTale.LOGGER.error("Exception while reading OpenVillagerConversionScreen: {}", err.toString());
            return null;
        }

        msg.messageIsValid = true;
        return msg;
    }

    public static void handle(OpenVillagerConversionScreen msg) {
        if (msg.isMessageValid()) {
            Client.handle(msg);
        }
    }

    private static class Client {
        private static void handle(OpenVillagerConversionScreen msg) {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new VillagerConversionScreen(msg.villagerEntityId));
        }
    }

    public int getVillagerEntityId() {
        return villagerEntityId;
    }
}
