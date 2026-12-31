package org.sosly.villagetale.network.packets.serverbound;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.helper.LedgerSession.Mode;
import org.sosly.villagetale.helper.LedgerSession;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.PacketTransport;

public class SetLedgerMode extends BasePacket {
    public static final Type<SetLedgerMode> TYPE = packetType("set_ledger_mode");

    @Override
    public Type<SetLedgerMode> type() {
        return TYPE;
    }

    private final Mode mode;

    private SetLedgerMode(Mode mode) {
        this.mode = mode;
    }

    public static void send(Mode mode) {
        PacketTransport.sendToServer(new SetLedgerMode(mode));
    }

    public static void encode(SetLedgerMode msg, FriendlyByteBuf buffer) {
        buffer.writeEnum(msg.mode);
    }

    public static SetLedgerMode decode(FriendlyByteBuf buffer) {
        try {
            SetLedgerMode msg = new SetLedgerMode(buffer.readEnum(Mode.class));
            msg.messageIsValid = true;
            return msg;
        } catch (IndexOutOfBoundsException | IllegalArgumentException err) {
            VillageTale.LOGGER.error("Exception while reading SetLedgerMode: {}", err.toString());
            return null;
        }
    }

    public static void handle(SetLedgerMode msg, ServerPlayer player) {
        if (!msg.isMessageValid()) {
            return;
        }
        if (player != null) {
            LedgerSession.update(player, msg.mode);
        }
    }
}
