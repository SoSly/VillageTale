package org.sosly.villagetale.network.packets.serverbound;

import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.PacketTransport;
import org.sosly.villagetale.network.packets.clientbound.RemoveZoneBoundary;
import org.sosly.villagetale.network.packets.clientbound.SyncVillageCapability;

public class DeleteZone extends BasePacket {
    public static final Type<DeleteZone> TYPE = packetType("delete_zone");

    @Override
    public Type<DeleteZone> type() {
        return TYPE;
    }

    private final UUID villageId;
    private final UUID zoneId;

    private DeleteZone(UUID villageId, UUID zoneId) {
        this.villageId = villageId;
        this.zoneId = zoneId;
    }

    public static void send(UUID villageId, UUID zoneId) {
        DeleteZone packet = new DeleteZone(villageId, zoneId);
        PacketTransport.sendToServer(packet);
    }

    public static void encode(DeleteZone msg, FriendlyByteBuf buffer) {
        buffer.writeUUID(msg.villageId);
        buffer.writeUUID(msg.zoneId);
    }

    public static DeleteZone decode(FriendlyByteBuf buffer) {
        DeleteZone msg;

        try {
            UUID villageId = buffer.readUUID();
            UUID zoneId = buffer.readUUID();
            msg = new DeleteZone(villageId, zoneId);
        } catch (IndexOutOfBoundsException | IllegalArgumentException err) {
            VillageTale.LOGGER.error("Exception while reading DeleteZone: {}", err.toString());
            return null;
        }

        msg.messageIsValid = true;
        return msg;
    }

    public static void handle(DeleteZone msg, ServerPlayer player) {
        if (!msg.isMessageValid()) {
            return;
        }
        if (player == null) {
            return;
        }

        IVillageCapability villageCapability = LedgerAccess.resolve(player, msg.villageId);
        if (villageCapability == null) {
            return;
        }

        IVillageZone zone = villageCapability.getZones().stream()
            .filter(z -> z.getUUID().equals(msg.zoneId))
            .findFirst()
            .orElse(null);

        if (zone == null) {
            player.sendSystemMessage(Component.literal("Zone not found"));
            return;
        }

        if (zone.getType() != null && "townhall".equals(zone.getType().getID().getPath())) {
            player.sendSystemMessage(Component.translatable("villagetale.command.zone.cannot_delete_townhall"));
            return;
        }

        if (!villageCapability.removeZone(msg.zoneId)) {
            return;
        }

        RemoveZoneBoundary.sendToPlayer(player, msg.zoneId);
        SyncVillageCapability.send(player, villageCapability);
    }

    public UUID getVillageId() {
        return villageId;
    }

    public UUID getZoneId() {
        return zoneId;
    }
}
