package org.sosly.villagetale.network.packets.serverbound;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.helper.HomeBeds;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.helper.LedgerSession;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.NetworkHandler;
import org.sosly.villagetale.network.ServerPacketHandler;

public final class AssignBed extends BasePacket {
    private final UUID villageId;
    private final BlockPos bed;
    private final UUID residentId;

    AssignBed(UUID villageId, BlockPos bed, UUID residentId) {
        this.villageId = villageId;
        this.bed = bed;
        this.residentId = residentId;
        messageIsValid = true;
    }

    public static void send(UUID villageId, BlockPos bed, UUID residentId) {
        NetworkHandler.CHANNEL.sendToServer(new AssignBed(villageId, bed, residentId));
    }

    public static void encode(AssignBed msg, FriendlyByteBuf buffer) {
        buffer.writeUUID(msg.villageId);
        buffer.writeBlockPos(msg.bed);
        buffer.writeUUID(msg.residentId);
    }

    public static AssignBed decode(FriendlyByteBuf buffer) {
        return new AssignBed(buffer.readUUID(), buffer.readBlockPos(), buffer.readUUID());
    }

    public static void handle(AssignBed msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        if (!ServerPacketHandler.validateBasics(msg, context)) {
            return;
        }
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            IVillageCapability village = LedgerAccess.resolve(player, msg.villageId);
            if (village == null) {
                return;
            }
            if (!LedgerSession.editingBed(player, msg.villageId, msg.bed) || !player.canReach(msg.bed, 1.5)
                    || !msg.apply(player.serverLevel(), village)) {
                player.sendSystemMessage(Component.translatable("villagetale.ledger.invalid_assignment"));
            }
        });
    }

    boolean apply(ServerLevel level, IVillageCapability village) {
        Resident resident = village.getResidents().get(residentId);
        if (!villageId.equals(village.getUUID()) || resident == null || !level.hasChunkAt(bed) || !HomeBeds.isHead(level.getBlockState(bed))) {
            return false;
        }
        IVillageZone home = HomeBeds.zoneAt(village, bed);
        if (home == null || !home.getUUID().equals(resident.home())) {
            return false;
        }
        village.putResident(resident.withBed(bed));
        return true;
    }
}
