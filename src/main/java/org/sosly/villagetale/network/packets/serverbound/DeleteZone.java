package org.sosly.villagetale.network.packets.serverbound;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.NetworkHandler;
import org.sosly.villagetale.network.ServerPacketHandler;
import org.sosly.villagetale.network.packets.clientbound.RemoveZoneBoundary;
import org.sosly.villagetale.network.packets.clientbound.SyncVillageCapability;

import java.util.UUID;
import java.util.function.Supplier;

public class DeleteZone extends BasePacket {
    private final UUID villageId;
    private final UUID zoneId;

    private DeleteZone(UUID villageId, UUID zoneId) {
        this.villageId = villageId;
        this.zoneId = zoneId;
    }

    public static void send(UUID villageId, UUID zoneId) {
        DeleteZone packet = new DeleteZone(villageId, zoneId);
        NetworkHandler.CHANNEL.sendToServer(packet);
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

    public static void handle(DeleteZone msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        if (!ServerPacketHandler.validateBasics(msg, context)) {
            return;
        }

        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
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
            for (UUID id : zone.getAssignedVillagers()) {
                Resident resident = villageCapability.getResidents().get(id);
                if (resident != null && player.serverLevel().getEntity(id) instanceof Villager villager) {
                    villager.applyAssignments(player.serverLevel(), resident);
                }
            }

            RemoveZoneBoundary.sendToPlayer(player, msg.zoneId);
            SyncVillageCapability.send(player, villageCapability);
        });
    }

    public UUID getVillageId() {
        return villageId;
    }

    public UUID getZoneId() {
        return zoneId;
    }
}
