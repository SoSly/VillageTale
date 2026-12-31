package org.sosly.villagetale.data;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.capability.village.VillageCapability;
import org.sosly.villagetale.data.Production.Demand;
import org.sosly.villagetale.zone.VillageStorage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ProductionTest {
    private final ResourceLocation bread = ResourceLocation.parse("minecraft:bread");
    private final ResourceLocation wheat = ResourceLocation.parse("minecraft:wheat");
    private final UUID first = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();
    private final VillageCapability village = new VillageCapability();
    private final Production production = village.getProduction();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void targetsPersistWithoutResidentsAndSyncWithoutRuntimeState() {
        village.setUUID(UUID.randomUUID());
        village.setName("Willowbrook");
        LevelChunk chunk = mock(LevelChunk.class);
        village.setChunk(chunk);
        assertTrue(production.add(Map.of(bread, 0, wheat, 128)));
        verify(chunk).setUnsaved(true);
        assertTrue(production.claim(wheat, first, 128, 10));
        assertTrue(production.edit(wheat, 64));
        for (var tag : Set.of(village.serializeNBT(), village.serializeForLedger())) {
            VillageCapability copy = new VillageCapability();
            copy.deserializeNBT(tag);
            assertEquals(Map.of(bread, 0, wheat, 64), copy.getProduction().targets());
            assertEquals(Demand.NEEDED, copy.getProduction().demand(wheat, 10));
            assertEquals(Demand.SATISFIED, copy.getProduction().demand(bread, 10));
        }
    }

    @Test
    void rejectsInvalidOrStaleChangesWithoutPartiallyApplyingBatches() {
        assertFalse(production.add(Map.of(bread, -1)));
        assertFalse(production.add(Map.of(ResourceLocation.parse("missing:item"), 3)));
        assertFalse(production.add(Map.of(ResourceLocation.parse("minecraft:air"), 3)));
        assertFalse(production.edit(bread, 1));
        assertTrue(production.add(Map.of(bread, 1)));
        assertFalse(production.add(Map.of(wheat, 1, bread, 2)));
        assertFalse(production.edit(bread, -1));
        assertFalse(production.remove(wheat));
        assertEquals(Map.of(bread, 1), production.targets());
    }

    @Test
    void unlimitedNeedsNeitherClaimsNorScansAndZeroIsNotUnlimited() {
        VillageStorage storage = mock(VillageStorage.class);
        ServerLevel level = mock(ServerLevel.class);
        assertTrue(production.claim(bread, first, 1, 1));
        assertFalse(production.hasClaim(bread, first, 1));
        production.refresh(level, storage);
        production.add(Map.of(bread, 0));
        assertFalse(production.claim(bread, first, 1, 2));
        assertTrue(production.remove(bread));
        assertEquals(Demand.UNLIMITED, production.demand(bread, 3));
        production.refresh(level, storage);
        verifyNoInteractions(storage);
    }

    @Test
    void stockAndWholeBatchesShareDemandWithoutRevokingExistingClaims() {
        VillageStorage storage = mock(VillageStorage.class);
        ServerLevel level = mock(ServerLevel.class);
        production.add(Map.of(bread, 10));
        when(storage.count(level, Set.of(bread))).thenReturn(new HashMap<>(Map.of(bread, 5L))).thenReturn(new HashMap<>(Map.of(bread, 10L)));
        production.refresh(level, storage);
        assertFalse(production.claim(bread, first, 0, 10));
        assertTrue(production.claim(bread, first, 4, 10));
        assertFalse(production.claim(bread, first, 1, 10));
        assertTrue(production.claim(bread, second, 4, 10));
        assertFalse(production.claim(bread, UUID.randomUUID(), 1, 10));
        production.release(bread, UUID.randomUUID());
        assertEquals(Demand.SATISFIED, production.demand(bread, 10));
        production.release(bread, second);
        assertEquals(Demand.NEEDED, production.demand(bread, 10));
        production.refresh(level, storage);
        assertEquals(Demand.SATISFIED, production.demand(bread, 20));
        production.edit(bread, 0);
        assertTrue(production.hasClaim(bread, first, 20));
        production.remove(bread);
        assertTrue(production.hasClaim(bread, first, 20));
        production.release(bread, first);
        assertFalse(production.hasClaim(bread, first, 20));
    }

    @Test
    void claimsExpireAtTwoMinutesAndDoNotOverflow() {
        production.add(Map.of(bread, Integer.MAX_VALUE));
        assertTrue(production.claim(bread, first, 1, 100));
        assertTrue(production.claim(bread, second, Integer.MAX_VALUE, 100));
        assertEquals(Demand.SATISFIED, production.demand(bread, 2499));
        assertFalse(production.hasClaim(bread, first, 2500));
        assertEquals(Demand.NEEDED, production.demand(bread, 2500));
        assertTrue(production.claim(bread, first, 1, 2500));
    }

    @Test
    void reassignmentReleasesOnlyThatWorkersProducts() {
        Resident resident = new Resident(first, "A", wheat, null, UUID.randomUUID());
        village.putResident(resident);
        production.add(Map.of(bread, 2, wheat, 2));
        production.claim(bread, first, 1, 0);
        production.claim(wheat, first, 1, 0);
        production.claim(bread, second, 1, 0);
        village.putResident(resident.withWorkplace(null));
        assertFalse(production.hasClaim(bread, first, 1));
        assertFalse(production.hasClaim(wheat, first, 1));
        assertTrue(production.hasClaim(bread, second, 1));
    }
}
