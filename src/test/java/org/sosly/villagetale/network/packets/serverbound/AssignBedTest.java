package org.sosly.villagetale.network.packets.serverbound;

import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.capability.village.VillageCapability;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.profession.professions.Miner;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.shape.Point;
import org.sosly.villagetale.zone.type.Home;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AssignBedTest {
    private final ServerLevel level = mock(ServerLevel.class);
    private final VillageCapability village = new VillageCapability();
    private final UUID id = UUID.randomUUID();
    private final UUID home = UUID.randomUUID();
    private final BlockPos bed = new BlockPos(-33, 56, 12);
    private final BlockState head = Blocks.BLUE_BED.defaultBlockState().setValue(BedBlock.PART, BedPart.HEAD);
    private final Resident miner = new Resident(UUID.randomUUID(), "Sam", Miner.ID, home, null);
    private final AssignBed assignment = new AssignBed(id, bed, miner.id());

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void setUp() {
        village.setUUID(id);
        village.addZone(new Zone(null, home, village, 0, new Point(bed), new Home()));
        village.putResident(miner);
        when(level.hasChunkAt(bed)).thenReturn(true);
        when(level.getBlockState(bed)).thenReturn(head);
    }

    @Test
    void assigningAnOccupiedBedDisplacesItsPreviousOwnerEvenIfUnloaded() {
        Resident other = new Resident(UUID.randomUUID(), "Lee", Miner.ID, home, null);
        village.putResident(other.withBed(bed));
        when(level.getBlockState(bed)).thenReturn(head.setValue(BedBlock.OCCUPIED, true));
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            AssignBed.encode(assignment, buffer);
            assertTrue(AssignBed.decode(buffer).apply(level, village));
        } finally {
            buffer.release();
        }
        assertEquals(miner.withBed(bed), village.getResidents().get(miner.id()));
        assertEquals(other, village.getResidents().get(other.id()));
    }

    @Test
    void rejectsStaleOrForeignSelections() {
        assertFalse(new AssignBed(UUID.randomUUID(), bed, miner.id()).apply(level, village));
        assertFalse(new AssignBed(id, bed, UUID.randomUUID()).apply(level, village));
        when(level.hasChunkAt(bed)).thenReturn(false);
        assertFalse(assignment.apply(level, village));
        when(level.hasChunkAt(bed)).thenReturn(true);
        when(level.getBlockState(bed)).thenReturn(Blocks.AIR.defaultBlockState());
        assertFalse(assignment.apply(level, village));
        when(level.getBlockState(bed)).thenReturn(head.setValue(BedBlock.PART, BedPart.FOOT));
        assertFalse(assignment.apply(level, village));
        when(level.getBlockState(bed)).thenReturn(head);
        assertEquals(miner, village.getResidents().get(miner.id()));
        village.putResident(miner.withHome(UUID.randomUUID()));
        assertFalse(assignment.apply(level, village));
    }
}
