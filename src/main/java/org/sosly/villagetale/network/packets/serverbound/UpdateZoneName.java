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
import org.sosly.villagetale.network.packets.clientbound.SyncVillageCapability;

public class UpdateZoneName extends BasePacket {
    public static final Type<UpdateZoneName> TYPE = packetType("update_zone_name");

    @Override
    public Type<UpdateZoneName> type() {
        return TYPE;
    }

    private final UUID villageId;
    private final UUID zoneId;
    private final String newName;

    private UpdateZoneName(UUID villageId, UUID zoneId, String newName) {
        this.villageId = villageId;
        this.zoneId = zoneId;
        this.newName = newName;
    }

    public static void send(UUID villageId, UUID zoneId, String newName) {
        UpdateZoneName packet = new UpdateZoneName(villageId, zoneId, newName);
        PacketTransport.sendToServer(packet);
    }

    public static void encode(UpdateZoneName msg, FriendlyByteBuf buffer) {
        buffer.writeUUID(msg.villageId);
        buffer.writeUUID(msg.zoneId);
        buffer.writeUtf(msg.newName);
    }

    public static UpdateZoneName decode(FriendlyByteBuf buffer) {
        UpdateZoneName msg;

        try {
            UUID villageId = buffer.readUUID();
            UUID zoneId = buffer.readUUID();
            String newName = buffer.readUtf();
            msg = new UpdateZoneName(villageId, zoneId, newName);
        } catch (IndexOutOfBoundsException | IllegalArgumentException err) {
            VillageTale.LOGGER.error("Exception while reading UpdateZoneName: {}", err.toString());
            return null;
        }

        msg.messageIsValid = true;
        return msg;
    }

    public static void handle(UpdateZoneName msg, ServerPlayer player) {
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

        if (msg.newName == null || msg.newName.trim().isEmpty()) {
            player.sendSystemMessage(Component.literal("Zone name cannot be empty"));
            return;
        }

        if (msg.newName.length() > 64) {
            player.sendSystemMessage(Component.literal("Zone name is too long (max 64 characters)"));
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

        zone.setName(msg.newName);

        SyncVillageCapability.send(player, villageCapability);
    }

    public UUID getVillageId() {
        return villageId;
    }

    public UUID getZoneId() {
        return zoneId;
    }

    public String getNewName() {
        return newName;
    }
}
