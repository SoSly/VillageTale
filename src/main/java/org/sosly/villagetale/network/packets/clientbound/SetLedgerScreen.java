package org.sosly.villagetale.network.packets.clientbound;

import java.util.UUID;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.client.VillageDataManager;
import org.sosly.villagetale.client.ZoneCreationManager;
import org.sosly.villagetale.gui.ledger.MayorsLedgerScreen;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.ClientPacketHandler;
import org.sosly.villagetale.network.NetworkHandler;

public class SetLedgerScreen extends BasePacket {
    private final UUID villageId;
    private final boolean open;
    private final BlockPos bed;

    private SetLedgerScreen(UUID villageId, boolean open, @Nullable BlockPos bed) {
        this.villageId = villageId;
        this.open = open;
        this.bed = bed;
    }

    public static void send(ServerPlayer player, UUID villageId, boolean open) {
        send(player, villageId, open, null);
    }

    public static void send(ServerPlayer player, UUID villageId, boolean open, @Nullable BlockPos bed) {
        SetLedgerScreen packet = new SetLedgerScreen(villageId, open, bed);
        NetworkHandler.CHANNEL.sendTo(packet, player.connection.connection, NetworkDirection.PLAY_TO_CLIENT);
    }

    public static void encode(SetLedgerScreen msg, FriendlyByteBuf buffer) {
        buffer.writeUUID(msg.villageId);
        buffer.writeBoolean(msg.open);
        buffer.writeNullable(msg.bed, FriendlyByteBuf::writeBlockPos);
    }

    public static SetLedgerScreen decode(FriendlyByteBuf buffer) {
        try {
            SetLedgerScreen msg = new SetLedgerScreen(buffer.readUUID(), buffer.readBoolean(), buffer.readNullable(FriendlyByteBuf::readBlockPos));
            msg.messageIsValid = true;
            return msg;
        } catch (IndexOutOfBoundsException | IllegalArgumentException err) {
            VillageTale.LOGGER.error("Exception while reading SetLedgerScreen: {}", err.toString());
            return null;
        }
    }

    public static void handle(SetLedgerScreen msg, Supplier<NetworkEvent.Context> ctx) {
        ClientPacketHandler.enqueue(msg, ctx.get(), () -> Client.handle(msg));
    }

    private static class Client {
        private static void handle(SetLedgerScreen msg) {
            if (msg.open) {
                Minecraft.getInstance().setScreen(new MayorsLedgerScreen(msg.villageId, msg.bed));
                return;
            }
            VillageDataManager data = VillageDataManager.getInstance();
            if (data.details() != null && msg.villageId.equals(data.details().info().getVillageId())) {
                data.clear();
            }
            ZoneCreationManager manager = ZoneCreationManager.getInstance();
            if (msg.villageId.equals(manager.getVillageId())) {
                manager.cancel();
            }
        }
    }
}
