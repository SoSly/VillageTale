package org.sosly.villagetale.network.packets.clientbound;

import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import org.sosly.villagetale.data.ResidentRecord;
import org.sosly.villagetale.gui.ledger.ResidentRecordScreen;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.PacketTransport;

public final class OpenResidentRecord extends BasePacket {
    public static final Type<OpenResidentRecord> TYPE = packetType("open_resident_record");

    @Override
    public Type<OpenResidentRecord> type() {
        return TYPE;
    }

    private final ResidentRecord record;

    private OpenResidentRecord(ResidentRecord record) {
        this.record = record;
    }

    public static void send(ServerPlayer player, ResidentRecord record) {
        PacketTransport.send(player, new OpenResidentRecord(record));
    }

    public static void encode(OpenResidentRecord msg, FriendlyByteBuf buffer) {
        msg.record.write(buffer);
    }

    public static OpenResidentRecord decode(FriendlyByteBuf buffer) {
        OpenResidentRecord msg = new OpenResidentRecord(ResidentRecord.read(buffer));
        msg.messageIsValid = true;
        return msg;
    }

    public static void handle(OpenResidentRecord msg) {
        if (msg.isMessageValid()) {
            Client.open(msg.record);
        }
    }

    private static class Client {
        private static void open(ResidentRecord record) {
            Minecraft.getInstance().setScreen(new ResidentRecordScreen(record));
        }
    }
}
