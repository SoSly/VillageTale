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
        try {
            var constructor = Ticket.class.getDeclaredConstructor(TicketType.class, int.class, Object.class);
            constructor.setAccessible(true);
            return constructor.newInstance(type, level, key);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    static void add(ServerChunkCache chunks, ChunkPos pos, UUID id) {
        verify(chunks).addRegionTicket(VillageSimulation.VILLAGE, pos, 2, id);
    }

    static void remove(ServerChunkCache chunks, ChunkPos pos, UUID id) {
        verify(chunks).removeRegionTicket(VillageSimulation.VILLAGE, pos, 2, id);
    }
}
