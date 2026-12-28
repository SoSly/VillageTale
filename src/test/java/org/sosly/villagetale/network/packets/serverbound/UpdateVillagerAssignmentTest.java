package org.sosly.villagetale.network.packets.serverbound;

import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.capability.village.VillageCapability;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.network.packets.serverbound.UpdateVillagerAssignment.Field;
import org.sosly.villagetale.profession.professions.Commoner;
import org.sosly.villagetale.profession.professions.Herder;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.shape.Point;
import org.sosly.villagetale.zone.type.Home;
import org.sosly.villagetale.zone.type.Pen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdateVillagerAssignmentTest {
    private final VillageCapability village = new VillageCapability();
    private final UUID id = UUID.randomUUID();
    private final UUID home = UUID.randomUUID();
    private final UUID work = UUID.randomUUID();
    private final Resident resident = new Resident(id, "Robin", Herder.ID, null, work);

    @BeforeEach
    void setUp() {
        village.setUUID(UUID.randomUUID());
        village.setName("Oak");
        village.putResident(resident);
    }

    @Test
    void unloadedResidentRetainsAssignmentThroughSaveAndLedgerSync() {
        VillageCapability saved = new VillageCapability();
        saved.deserializeNBT(village.serializeNBT());
        VillageCapability synced = new VillageCapability();
        synced.deserializeNBT(saved.serializeForLedger());
        assertEquals(resident, synced.getResidents().get(id));
        assertEquals(village.getVillagerUUIDs(), synced.getVillagerUUIDs());
    }

    @Test
    void checksMembershipAndHomeTypeAtReceiptAndNeverOverwritesAnotherColumn() {
        village.addZone(new Zone(null, home, village, 0, new Point(BlockPos.ZERO), new Home()));
        village.addZone(new Zone(null, work, village, 1, new Point(BlockPos.ZERO), new Pen()));
        assertNull(new UpdateVillagerAssignment(village.getUUID(), id, Field.HOME, null, work).validate(village));
        UpdateVillagerAssignment update = new UpdateVillagerAssignment(village.getUUID(), id, Field.HOME, null, home);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            UpdateVillagerAssignment.encode(update, buffer);
            update = UpdateVillagerAssignment.decode(buffer);
        } finally {
            buffer.release();
        }
        village.putResident(update.validate(village));
        assertEquals(resident.withHome(home), village.getResidents().get(id));
        assertTrue(village.getZones().stream().allMatch(z -> z.getAssignedVillagers().contains(id)));
        village.removeZone(home);
        assertEquals(resident, village.getResidents().get(id));
        assertNull(update.validate(village));
        village.removeVillagerByUUID(id);
        assertNull(new UpdateVillagerAssignment(village.getUUID(), id, Field.WORKPLACE, null, null).validate(village));
        assertTrue(village.getZones().get(0).getAssignedVillagers().isEmpty());
    }

    @Test
    void onlyChangingProfessionClearsWorkplace() {
        Resident assigned = resident.withHome(home);
        assertFalse(assigned.needsAttention());
        assertEquals(assigned, assigned.withProfession(Herder.ID));
        Resident commoner = assigned.withProfession(Commoner.ID);
        assertNull(commoner.workplace());
        assertEquals(home, commoner.home());
        assertFalse(commoner.requiresWorkplace());
        assertTrue(commoner.needsAttention());
        assertTrue(commoner.withProfession(Herder.ID).needsAttention());
    }
}
