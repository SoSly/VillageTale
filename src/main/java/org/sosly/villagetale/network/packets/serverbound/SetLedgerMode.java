package org.sosly.villagetale.network.packets.serverbound;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.helper.LedgerSession;
import org.sosly.villagetale.helper.LedgerSession.Mode;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.NetworkHandler;
import org.sosly.villagetale.network.ServerPacketHandler;

public class SetLedgerMode extends BasePacket {
    private final Mode mode;

    private SetLedgerMode(Mode mode) {
        this.mode = mode;
    }

    public static void send(Mode mode) {
        NetworkHandler.CHANNEL.sendToServer(new SetLedgerMode(mode));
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

    public static void handle(SetLedgerMode msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        if (!ServerPacketHandler.validateBasics(msg, context)) {
            return;
        }
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                LedgerSession.update(player, msg.mode);
            }
        });
    }
}
