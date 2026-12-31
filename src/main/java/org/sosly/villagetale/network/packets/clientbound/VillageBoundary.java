package org.sosly.villagetale.network.packets.clientbound;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.client.BoundaryDataStorage;
import org.sosly.villagetale.data.VillageBoundaryData;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.PacketTransport;

public class VillageBoundary extends BasePacket {
    public static final Type<VillageBoundary> TYPE = packetType("village_boundary");

    @Override
    public Type<VillageBoundary> type() {
        return TYPE;
    }

    private final UUID villageId;
    private final ChunkPos centerChunk;
    private final int squadius;

    public VillageBoundary(UUID villageId, ChunkPos centerChunk, int squadius) {
        this.villageId = villageId;
        this.centerChunk = centerChunk;
        this.squadius = squadius;
    }

    public static void encode(VillageBoundary msg, FriendlyByteBuf buffer) {
        buffer.writeUUID(msg.villageId);
        buffer.writeVarInt(msg.centerChunk.x);
        buffer.writeVarInt(msg.centerChunk.z);
        buffer.writeVarInt(msg.squadius);
    }

    public static VillageBoundary decode(FriendlyByteBuf buffer) {
        VillageBoundary msg;

        try {
            UUID villageId = buffer.readUUID();
            int chunkX = buffer.readVarInt();
            int chunkZ = buffer.readVarInt();
            int squadius = buffer.readVarInt();
            msg = new VillageBoundary(villageId, new ChunkPos(chunkX, chunkZ), squadius);
        } catch (IndexOutOfBoundsException | IllegalArgumentException err) {
            VillageTale.LOGGER.error("Exception while reading VillageBoundary: {}", err.toString());
            return null;
        }

        msg.messageIsValid = true;
        return msg;
    }

    public static void send(ServerLevel level, UUID villageId, ChunkPos centerChunk, int squadius) {
        VillageBoundary packet = new VillageBoundary(villageId, centerChunk, squadius);
        PacketTransport.broadcast(level, packet);
    }

    public static void handle(VillageBoundary msg) {
        if (msg.isMessageValid()) {
            Client.handle(msg);
        }
    }

    private static class Client {
        private static void handle(VillageBoundary msg) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return;
            }

            VillageBoundaryData data = new VillageBoundaryData(mc.level, msg.villageId, msg.centerChunk, msg.squadius);
            BoundaryDataStorage.getInstance().addVillage(mc.level.dimension(), data);
        }
    }

    public UUID getVillageId() {
        return villageId;
    }

    public ChunkPos getCenterChunk() {
        return centerChunk;
    }

    public int getSquadius() {
        return squadius;
    }
}
