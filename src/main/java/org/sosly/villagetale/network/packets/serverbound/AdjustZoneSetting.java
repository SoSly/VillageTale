package org.sosly.villagetale.network.packets.serverbound;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.NetworkHandler;
import org.sosly.villagetale.network.ServerPacketHandler;
import org.sosly.villagetale.network.packets.clientbound.SyncVillageCapability;

public class AdjustZoneSetting extends BasePacket {
    private final UUID villageId;
    private final UUID zoneId;
    private final ResourceLocation key;
    private final int step;

    AdjustZoneSetting(UUID villageId, UUID zoneId, ResourceLocation key, int step) {
        this.villageId = villageId;
        this.zoneId = zoneId;
        this.key = key;
        this.step = step;
        messageIsValid = step == -1 || step == 1;
    }

    public static void send(UUID villageId, UUID zoneId, ResourceLocation key, int step) {
        NetworkHandler.CHANNEL.sendToServer(new AdjustZoneSetting(villageId, zoneId, key, step));
    }

    public static void encode(AdjustZoneSetting msg, FriendlyByteBuf buffer) {
        buffer.writeUUID(msg.villageId);
        buffer.writeUUID(msg.zoneId);
        buffer.writeResourceLocation(msg.key);
        buffer.writeByte(msg.step);
    }

    public static AdjustZoneSetting decode(FriendlyByteBuf buffer) {
        return new AdjustZoneSetting(buffer.readUUID(), buffer.readUUID(), buffer.readResourceLocation(), buffer.readByte());
    }

    public static void handle(AdjustZoneSetting msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        if (!ServerPacketHandler.validateBasics(msg, context)) {
            return;
        }
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            IVillageCapability village = VillagesHelper.getVillageCapability(player.serverLevel(), msg.villageId);
            if (village != null && msg.apply(village, player.getUUID())) {
                SyncVillageCapability.send(player, village, player.server);
            }
        });
    }

    boolean apply(IVillageCapability village, UUID playerId) {
        if (!isMessageValid() || !villageId.equals(village.getUUID()) || !village.hasPermission(playerId, IVillageCapability.Permission.OWNER)) {
            return false;
        }
        IVillageZone zone = village.getZones().stream().filter(z -> z.getUUID().equals(zoneId)).findFirst().orElse(null);
        if (zone == null || zone.getType() == null || zone.getShape() == null) {
            return false;
        }
        if (zone.getType().getSettings(zone.getShape()).stream().noneMatch(setting -> setting.id().equals(key))) {
            return false;
        }
        return zone.setConfiguration(key, zone.getConfiguration(key) + step);
    }
}
