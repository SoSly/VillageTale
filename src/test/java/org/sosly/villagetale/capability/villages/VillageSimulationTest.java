package org.sosly.villagetale.capability.villages;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.List;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.SortedArraySet;
import net.minecraft.util.Unit;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.data.VillageInfo;

import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.sosly.villagetale.capability.villages.VillageSimulation.VILLAGE;

class VillageSimulationTest {
    private final ServerChunkCache chunks = mock(ServerChunkCache.class);
    private final VillageSimulation simulation = new VillageSimulation();
    private final Long2ObjectOpenHashMap<SortedArraySet<Ticket<?>>> tickets = new Long2ObjectOpenHashMap<>();
    private final UUID id = UUID.randomUUID();
    private final ChunkPos center = new ChunkPos(-12, 10);
    private final VillageInfo village = new VillageInfo(id, null, center, "Oak", 1);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private void add(ChunkPos pos, Ticket<?> ticket) {
        tickets.computeIfAbsent(pos.toLong(), key -> SortedArraySet.create()).add(ticket);
    }

    @Test
    void playerReachesCornerThenForcedChunkKeepsVillageActiveUntilLastSourceLeaves() {
        ChunkPos outside = new ChunkPos(-19, 17);
        add(outside, TicketFixture.ticket(TicketType.PLAYER, 26, outside, false));
        simulation.reconcile(chunks, List.of(village), tickets);
        verifyNoInteractions(chunks);
        ChunkPos player = new ChunkPos(-18, 16);
        add(player, TicketFixture.ticket(TicketType.PLAYER, 26, player, false));
        simulation.reconcile(chunks, List.of(village), tickets);
        ChunkPos.rangeClosed(center, 1).forEach(pos -> {
            TicketFixture.add(chunks, pos, id);
            add(pos, TicketFixture.ticket(VILLAGE, 31, id, true));
        });
        verifyNoMoreInteractions(chunks);
        clearInvocations(chunks);
        tickets.remove(player.toLong());
        Ticket<ChunkPos> forced = TicketFixture.ticket(TicketType.FORCED, 31, center, false);
        add(center, forced);
        simulation.reconcile(chunks, List.of(village), tickets);
        verifyNoInteractions(chunks);
        tickets.get(center.toLong()).remove(forced);
        simulation.reconcile(chunks, List.of(village), tickets);
        ChunkPos.rangeClosed(center, 1).forEach(pos -> TicketFixture.remove(chunks, pos, id));
        verifyNoMoreInteractions(chunks);
    }

    @Test
    void movingSpawnAndTownHallRecalculatesCoverageAndRemovalReleasesIt() {
        add(new ChunkPos(-2, 0), TicketFixture.ticket(TicketType.START, 22, Unit.INSTANCE, false));
        simulation.reconcile(chunks, List.of(village), tickets);
        TicketFixture.add(chunks, center, id);
        tickets.clear();
        add(new ChunkPos(-1, 0), TicketFixture.ticket(TicketType.START, 22, Unit.INSTANCE, false));
        simulation.reconcile(chunks, List.of(village), tickets);
        TicketFixture.remove(chunks, center, id);
        village.setTownHallPos(new BlockPos(-160, 64, 144));
        simulation.reconcile(chunks, List.of(village), tickets);
        ChunkPos moved = new ChunkPos(-10, 9);
        TicketFixture.add(chunks, moved, id);
        simulation.reconcile(chunks, List.of(), tickets);
        TicketFixture.remove(chunks, moved, id);
    }

    @Test
    void movingAnActiveBoundaryOnlyChangesTheTwoOuterRows() {
        add(center, TicketFixture.ticket(TicketType.FORCED, 31, center, false));
        simulation.reconcile(chunks, List.of(village), tickets);
        clearInvocations(chunks);
        village.setTownHallPos(center.getMiddleBlockPosition(64).east(16));
        simulation.reconcile(chunks, List.of(village), tickets);
        for (int z = center.z - 1; z <= center.z + 1; z++) {
            TicketFixture.remove(chunks, new ChunkPos(center.x - 1, z), id);
            TicketFixture.add(chunks, new ChunkPos(center.x + 2, z), id);
        }
        verifyNoMoreInteractions(chunks);
    }

    @Test
    void onlyExternalEntityTickingTicketsQualify() {
        add(center, TicketFixture.ticket(VILLAGE, 31, UUID.randomUUID(), true));
        add(center, TicketFixture.ticket(TicketType.FORCED, 32, center, false));
        simulation.reconcile(chunks, List.of(village), tickets);
        verifyNoInteractions(chunks);
        add(center, TicketFixture.ticket(TicketType.create("other", UUID::compareTo), 31, UUID.randomUUID(), true));
        simulation.reconcile(chunks, List.of(village), tickets);
        TicketFixture.add(chunks, center, id);
    }
}
