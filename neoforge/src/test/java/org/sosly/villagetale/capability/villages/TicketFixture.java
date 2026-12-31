package org.sosly.villagetale.capability.villages;

import java.util.UUID;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

import static org.mockito.Mockito.verify;

final class TicketFixture {
    private TicketFixture() {}

    static <T> Ticket<T> ticket(TicketType<T> type, int level, T key, boolean force) {
        return new Ticket<>(type, level, key, force);
    }

    static void add(ServerChunkCache chunks, ChunkPos pos, UUID id) {
        verify(chunks).addRegionTicket(VillageSimulation.VILLAGE, pos, 2, id, true);
    }

    static void remove(ServerChunkCache chunks, ChunkPos pos, UUID id) {
        verify(chunks).removeRegionTicket(VillageSimulation.VILLAGE, pos, 2, id, true);
    }
}
