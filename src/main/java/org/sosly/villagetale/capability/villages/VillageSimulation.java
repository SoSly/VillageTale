package org.sosly.villagetale.capability.villages;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMaps;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.level.TickingTracker;
import net.minecraft.util.SortedArraySet;
import net.minecraft.world.level.ChunkPos;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.mixin.DistanceManagerAccessor;
import org.sosly.villagetale.mixin.TickingTrackerAccessor;

public final class VillageSimulation {
    static final TicketType<UUID> VILLAGE = TicketType.create("villagetale:village", UUID::compareTo);
    private static final int ENTITY_LEVEL = ChunkLevel.byStatus(FullChunkStatus.ENTITY_TICKING);
    private static final int DISTANCE = ChunkLevel.byStatus(FullChunkStatus.FULL) - ENTITY_LEVEL;
    private Map<UUID, Area> active = Map.of();

    void tick(ServerLevel level, Collection<VillageInfo> villages) {
        if (villages.isEmpty() && active.isEmpty()) {
            return;
        }
        ServerChunkCache chunks = level.getChunkSource();
        DistanceManagerAccessor distances = (DistanceManagerAccessor) chunks.chunkMap.getDistanceManager();
        TickingTracker tracker = distances.getVillageTaleTickingTracker();
        reconcile(chunks, villages, ((TickingTrackerAccessor) tracker).getVillageTaleTickets());
        if (!active.isEmpty()) {
            // Transient region tickets alone don't prevent the empty dimension's entity tick timeout.
            level.resetEmptyTime();
        }
    }

    void reconcile(ServerChunkCache chunks, Collection<VillageInfo> villages, Long2ObjectMap<SortedArraySet<Ticket<?>>> tickets) {
        Map<UUID, Area> next = new HashMap<>();
        for (Long2ObjectMap.Entry<SortedArraySet<Ticket<?>>> entry : Long2ObjectMaps.fastIterable(tickets)) {
            int radius = externalRadius(entry.getValue());
            if (radius < 0) {
                continue;
            }
            ChunkPos source = new ChunkPos(entry.getLongKey());
            for (VillageInfo village : villages) {
                ChunkPos center = village.getCenterChunk();
                if (center.getChessboardDistance(source) <= radius + village.getSquadius()) {
                    next.put(village.getVillageId(), new Area(center, village.getSquadius()));
                }
            }
            if (next.size() == villages.size()) {
                break;
            }
        }

        if (active.equals(next)) {
            return;
        }
        active.forEach((id, area) -> area.difference(next.get(id))
                .forEach(pos -> VillageTickets.remove(chunks, pos, DISTANCE, id)));
        next.forEach((id, area) -> area.difference(active.get(id))
                .forEach(pos -> VillageTickets.add(chunks, pos, DISTANCE, id)));
        active = next;
    }

    public static boolean hasTicket(TickingTracker tracker, ChunkPos pos) {
        SortedArraySet<Ticket<?>> tickets = ((TickingTrackerAccessor) tracker).getVillageTaleTickets().get(pos.toLong());
        return tickets != null && tickets.stream().anyMatch(ticket -> ticket.getType() == VILLAGE);
    }

    private static int externalRadius(SortedArraySet<Ticket<?>> tickets) {
        if (tickets.size() == 1 && tickets.first().getType() == VILLAGE) {
            return -1;
        }
        for (Ticket<?> ticket : tickets) {
            if (ticket.getType() != VILLAGE) {
                return ENTITY_LEVEL - ticket.getTicketLevel();
            }
        }
        return -1;
    }

    private record Area(ChunkPos center, int radius) {
        Stream<ChunkPos> difference(@Nullable Area other) {
            if (equals(other)) {
                return Stream.empty();
            }
            return ChunkPos.rangeClosed(center, radius)
                    .filter(pos -> other == null || other.center.getChessboardDistance(pos) > other.radius);
        }
    }
}
