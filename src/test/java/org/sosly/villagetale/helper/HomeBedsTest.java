package org.sosly.villagetale.helper;

import com.google.gson.JsonParser;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.capability.village.VillageCapability;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.profession.professions.Commoner;
import org.sosly.villagetale.profession.professions.Miner;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.type.Home;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HomeBedsTest {
    private final VillageCapability village = new VillageCapability();
    private final UUID homeId = UUID.randomUUID();
    private final Resident miner = new Resident(UUID.randomUUID(), "Sam", Miner.ID, homeId, null);
    private final Resident child = new Resident(UUID.randomUUID(), "Alex", Commoner.ID, homeId, null);
    private final BlockPos first = BlockPos.ZERO;
    private final BlockPos second = first.east();
    private final BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.PART, BedPart.HEAD);
    private final ServerLevel level = mock(ServerLevel.class);
    private final Villager villager = mock(Villager.class);
    private final Brain<Villager> brain = mock(Brain.class);
    private final LevelChunk chunk = mock(LevelChunk.class);
    private final Home type = new Home();
    private final Zone home = new Zone(null, homeId, village, 0, new Box(new AABB(0, 0, 0, 2, 1, 2)), type);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void setUp() {
        village.setUUID(UUID.randomUUID());
        village.setName("Oak");
        village.putResident(miner);
        village.putResident(child);
        type.onDatapackReload(JsonParser.parseString("""
                {"claims":{"type":"block","values":["minecraft:red_bed"]}}
                """).getAsJsonObject());
        when(chunk.getLevel()).thenReturn(level);
        when(villager.getBrain()).thenReturn(brain);
        when(villager.blockPosition()).thenReturn(first);
        when(level.getBlockState(any())).thenReturn(Blocks.AIR.defaultBlockState());
        when(level.getBlockState(first)).thenReturn(bed);
        when(level.getBlockState(second)).thenReturn(bed);
    }

    private BlockPos select(Resident resident) {
        village.setChunk(chunk);
        try {
            return HomeBeds.select(level, village, home, resident, villager);
        } finally {
            village.setChunk(null);
        }
    }

    @Test
    void automaticSelectionSkipsOwnedOccupiedAndFootBlocksThenRetries() {
        village.putResident(miner.withBed(select(miner)));
        assertEquals(first, village.getResidents().get(miner.id()).bed());
        when(level.getBlockState(first.south())).thenReturn(bed.setValue(BedBlock.PART, BedPart.FOOT));
        when(level.getBlockState(second)).thenReturn(bed.setValue(BedBlock.OCCUPIED, true));
        assertNull(select(child));
        when(level.getGameTime()).thenReturn(48000L);
        when(level.getBlockState(second)).thenReturn(bed);
        assertEquals(second, select(child));
    }

    @Test
    void missingBedIsOnlyGivenUpAtRestAndAnOccupantNeverEvictsTheOwner() {
        Resident assigned = miner.withBed(first);
        when(level.getBlockState(first)).thenReturn(Blocks.AIR.defaultBlockState());
        assertEquals(first, select(assigned));
        when(brain.isActive(Activity.REST)).thenReturn(true);
        assertEquals(second, select(assigned));
        when(level.getBlockState(first)).thenReturn(bed.setValue(BedBlock.OCCUPIED, true));
        assertEquals(first, select(assigned));
    }

    @Test
    void overrideReleasesBothPreviousAssignmentsWithoutSwappingEvenAcrossReload() {
        village.putResident(miner.withBed(first));
        village.putResident(child.withBed(second));
        village.putResident(miner.withBed(second));
        VillageCapability loaded = new VillageCapability();
        loaded.deserializeNBT(village.serializeNBT());
        assertEquals(miner.withBed(second), loaded.getResidents().get(miner.id()));
        assertEquals(child, loaded.getResidents().get(child.id()));
        assertEquals(first, select(child));
    }

    @Test
    void movingHomeReleasesTheBedButChangingJobsDoesNot() {
        Resident assigned = miner.withBed(first);
        assertEquals(first, assigned.withProfession(Commoner.ID).withWorkplace(UUID.randomUUID()).withHome(homeId).bed());
        assertNull(assigned.withHome(UUID.randomUUID()).bed());
        village.addZone(home);
        village.putResident(assigned);
        village.removeZone(homeId);
        assertNull(village.getResidents().get(miner.id()).bed());
    }

    @Test
    void eitherHalfResolvesToTheSameHeadInEveryDirection() {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockState foot = bed.setValue(BedBlock.PART, BedPart.FOOT).setValue(BedBlock.FACING, direction);
            assertEquals(first, HomeBeds.head(first.relative(direction.getOpposite()), foot));
            assertEquals(first, HomeBeds.head(first, bed.setValue(BedBlock.FACING, direction)));
        }
        assertNull(HomeBeds.head(first, Blocks.AIR.defaultBlockState()));
    }
}
