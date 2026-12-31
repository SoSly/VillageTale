package org.sosly.villagetale.capability.villages;

import java.util.UUID;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.ChunkPos;

final class VillageTickets {
    private VillageTickets() {}

    static void add(ServerChunkCache chunks, ChunkPos pos, int distance, UUID id) {
        chunks.addRegionTicket(VillageSimulation.VILLAGE, pos, distance, id, true);
    }

    static void remove(ServerChunkCache chunks, ChunkPos pos, int distance, UUID id) {
        chunks.removeRegionTicket(VillageSimulation.VILLAGE, pos, distance, id, true);
    }
}
