package org.sosly.villagetale.network.packets.clientbound;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.capability.village.VillageCapability;
import org.sosly.villagetale.client.VillageDataManager;
import org.sosly.villagetale.data.LedgerDetails;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.PacketTransport;

public class SyncVillageCapability extends BasePacket {
    public static final Type<SyncVillageCapability> TYPE = packetType("sync_village_capability");

    @Override
    public Type<SyncVillageCapability> type() {
        return TYPE;
    }

    private final CompoundTag villageData;

    private SyncVillageCapability(CompoundTag villageData) {
        this.villageData = villageData;
    }

    public static void open(ServerPlayer player, IVillageCapability capability) {
        VillageInfo info = Capabilities.villages(player.serverLevel())
                .map(villages -> villages.getVillageById(capability.getUUID())).orElse(null);
        if (info != null && capability instanceof VillageCapability village) {
            CompoundTag data = village.serializeForLedger();
            data.put("ledger", LedgerDetails.collect(player.serverLevel(), info, village).serializeNBT());
            sendData(player, data);
        }
    }

    public static void ledgerChanged(ServerLevel level, IVillageCapability village) {
        VillageInfo info = Capabilities.villages(level)
                .map(villages -> villages.getVillageById(village.getUUID())).orElse(null);
        for (ServerPlayer player : level.players()) {
            if (village.hasPermission(player.getUUID(), IVillageCapability.Permission.OWNER) && LedgerAccess.canUse(player, info)) {
                send(player, village);
            }
        }
    }

    public static void send(ServerPlayer player, IVillageCapability capability) {
        if (capability instanceof VillageCapability village) {
            sendData(player, village.serializeForLedger());
        }
    }

    private static void sendData(ServerPlayer player, CompoundTag data) {
        SyncVillageCapability packet = new SyncVillageCapability(data);
        PacketTransport.send(player, packet);
    }

    public static void encode(SyncVillageCapability msg, FriendlyByteBuf buffer) {
        buffer.writeNbt(msg.villageData);
    }

    public static SyncVillageCapability decode(FriendlyByteBuf buffer) {
        SyncVillageCapability msg;

        try {
            CompoundTag villageData = buffer.readNbt();
            msg = new SyncVillageCapability(villageData);
        } catch (Exception err) {
            VillageTale.LOGGER.error("Exception while reading SyncVillageCapability: {}", err.toString());
            return null;
        }

        msg.messageIsValid = true;
        return msg;
    }

    public static void handle(SyncVillageCapability msg) {
        if (msg.isMessageValid()) {
            Client.handle(msg);
        }
    }

    private static class Client {
        private static void handle(SyncVillageCapability msg) {
            VillageCapability capability = new VillageCapability();
            capability.deserializeNBT(msg.villageData);
            VillageDataManager manager = VillageDataManager.getInstance();
            if (msg.villageData.contains("ledger")) {
                manager.setDetails(LedgerDetails.deserializeNBT(msg.villageData.getCompound("ledger")));
            }
            manager.updateVillageData(capability.getUUID(), capability);
        }
    }
}
