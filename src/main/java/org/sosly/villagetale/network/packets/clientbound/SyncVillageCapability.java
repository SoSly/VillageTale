package org.sosly.villagetale.network.packets.clientbound;

import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.capability.village.VillageCapability;
import org.sosly.villagetale.client.VillageDataManager;
import org.sosly.villagetale.data.LedgerDetails;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.ClientPacketHandler;
import org.sosly.villagetale.network.NetworkHandler;

public class SyncVillageCapability extends BasePacket {
    private final CompoundTag villageData;

    private SyncVillageCapability(CompoundTag villageData) {
        this.villageData = villageData;
    }

    public static void open(ServerPlayer player, IVillageCapability capability) {
        VillageInfo info = player.serverLevel().getCapability(Capabilities.VILLAGES_CAPABILITY)
                .map(villages -> villages.getVillageById(capability.getUUID())).orElse(null);
        if (info != null && capability instanceof VillageCapability village) {
            CompoundTag data = village.serializeForLedger();
            data.put("ledger", LedgerDetails.collect(player.serverLevel(), info, village).serializeNBT());
            sendData(player, data);
        }
    }

    public static void residentsChanged(ServerLevel level, IVillageCapability village) {
        VillageInfo info = level.getCapability(Capabilities.VILLAGES_CAPABILITY)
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
        NetworkHandler.CHANNEL.sendTo(packet, player.connection.connection, NetworkDirection.PLAY_TO_CLIENT);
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

    public static void handle(SyncVillageCapability msg, Supplier<NetworkEvent.Context> ctx) {
        ClientPacketHandler.enqueue(msg, ctx.get(), () -> Client.handle(msg));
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
