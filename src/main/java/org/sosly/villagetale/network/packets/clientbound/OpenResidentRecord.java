package org.sosly.villagetale.network.packets.clientbound;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import org.sosly.villagetale.data.ResidentRecord;
import org.sosly.villagetale.gui.ledger.ResidentRecordScreen;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.ClientPacketHandler;
import org.sosly.villagetale.network.NetworkHandler;

public final class OpenResidentRecord extends BasePacket {
    private final ResidentRecord record;

    private OpenResidentRecord(ResidentRecord record) {
        this.record = record;
    }

    public static void send(ServerPlayer player, ResidentRecord record) {
        NetworkHandler.CHANNEL.sendTo(new OpenResidentRecord(record), player.connection.connection, NetworkDirection.PLAY_TO_CLIENT);
    }

    public static void encode(OpenResidentRecord msg, FriendlyByteBuf buffer) {
        msg.record.write(buffer);
    }

    public static OpenResidentRecord decode(FriendlyByteBuf buffer) {
        OpenResidentRecord msg = new OpenResidentRecord(ResidentRecord.read(buffer));
        msg.messageIsValid = true;
        return msg;
    }

    public static void handle(OpenResidentRecord msg, Supplier<NetworkEvent.Context> ctx) {
        ClientPacketHandler.enqueue(msg, ctx.get(), () -> Client.open(msg.record));
    }

    private static class Client {
        private static void open(ResidentRecord record) {
            Minecraft.getInstance().setScreen(new ResidentRecordScreen(record));
        }
    }
}
