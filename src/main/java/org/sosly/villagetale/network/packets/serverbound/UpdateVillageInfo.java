package org.sosly.villagetale.network.packets.serverbound;

import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.api.capability.IVillagesCapability;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.PacketTransport;
import org.sosly.villagetale.network.packets.clientbound.SyncVillageCapability;

public class UpdateVillageInfo extends BasePacket {
    public static final Type<UpdateVillageInfo> TYPE = packetType("update_village_info");

    @Override
    public Type<UpdateVillageInfo> type() {
        return TYPE;
    }

    private final UUID villageId;
    private final String newName;

    private UpdateVillageInfo(UUID villageId, String newName) {
        this.villageId = villageId;
        this.newName = newName;
    }

    public static void send(UUID villageId, String newName) {
        UpdateVillageInfo packet = new UpdateVillageInfo(villageId, newName);
        PacketTransport.sendToServer(packet);
    }

    public static void encode(UpdateVillageInfo msg, FriendlyByteBuf buffer) {
        buffer.writeUUID(msg.villageId);
        buffer.writeUtf(msg.newName);
    }

    public static UpdateVillageInfo decode(FriendlyByteBuf buffer) {
        UpdateVillageInfo msg;

        try {
            UUID villageId = buffer.readUUID();
            String newName = buffer.readUtf();
            msg = new UpdateVillageInfo(villageId, newName);
        } catch (IndexOutOfBoundsException | IllegalArgumentException err) {
            VillageTale.LOGGER.error("Exception while reading UpdateVillageInfo: {}", err.toString());
            return null;
        }

        msg.messageIsValid = true;
        return msg;
    }

    public static void handle(UpdateVillageInfo msg, ServerPlayer player) {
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
            player.sendSystemMessage(Component.literal("Village name cannot be empty"));
            return;
        }

        if (msg.newName.length() > 64) {
            player.sendSystemMessage(Component.literal("Village name is too long (max 64 characters)"));
            return;
        }

        IVillagesCapability villagesCapability = Capabilities.villages(player.serverLevel()).orElse(null);
        if (villagesCapability == null) {
            return;
        }
        boolean success = villagesCapability.updateVillageName(msg.villageId, msg.newName);
        if (success) {
            villageCapability.setName(msg.newName);
        } else {
            player.sendSystemMessage(Component.translatable("villagetale.ledger.name_taken"));
        }
        SyncVillageCapability.send(player, villageCapability);
    }

    public UUID getVillageId() {
        return villageId;
    }

    public String getNewName() {
        return newName;
    }
}
