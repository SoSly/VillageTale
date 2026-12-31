package org.sosly.villagetale.network.packets.serverbound;

import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.api.IProfession;
import org.sosly.villagetale.api.ZoneSetting;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.profession.ProfessionRegistry;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.type.Pen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdjustZoneSettingTest {
    private final UUID owner = UUID.randomUUID();
    private final UUID villageId = UUID.randomUUID();
    private final UUID zoneId = UUID.randomUUID();
    private final IVillageCapability village = mock(IVillageCapability.class);
    private final Zone zone = new Zone(null, zoneId, village, 1, new Box(new AABB(0, 0, 0, 2, 4, 2)), new Pen());

    @BeforeEach
    void setUp() {
        when(village.getUUID()).thenReturn(villageId);
        when(village.getZones()).thenReturn(List.of(zone));
        when(village.hasPermission(owner, IVillageCapability.Permission.OWNER)).thenReturn(true);
    }

    @Test
    void repeatedClicksUseCurrentServerValueAndRespectBounds() {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            AdjustZoneSetting.encode(new AdjustZoneSetting(villageId, zoneId, Pen.CULLING_LIMIT, -1), buffer);
            AdjustZoneSetting minus = AdjustZoneSetting.decode(buffer);
            assertTrue(minus.apply(village, owner));
            assertTrue(minus.apply(village, owner));
            assertTrue(minus.apply(village, owner));
            assertFalse(minus.apply(village, owner));
            assertEquals(1, zone.getConfiguration(Pen.CULLING_LIMIT));
            assertTrue(new AdjustZoneSetting(villageId, zoneId, Pen.CULLING_LIMIT, 1).apply(village, owner));
            assertEquals(2, zone.getConfiguration(Pen.CULLING_LIMIT));
            assertEquals(4, zone.getConfiguration(Pen.BREEDING_LIMIT));
        } finally {
            buffer.release();
        }
    }

    @Test
    void onlyTheOwnerCanToggleDepositsAtAWorkplace() {
        Zone zone = new Zone(null, zoneId, village, 1, new Box(new AABB(0, 0, 0, 2, 4, 2)), new Pen() {
            @Override
            public ResourceLocation getID() {
                return ResourceLocation.fromNamespaceAndPath("test", "workplace");
            }
        });
        when(village.getZones()).thenReturn(List.of(zone));
        var key = ZoneSetting.DEPOSIT_LOCALLY.id();
        var enable = new AdjustZoneSetting(villageId, zoneId, key, 1);
        IProfession job = mock(IProfession.class);
        when(job.getID()).thenReturn(ResourceLocation.fromNamespaceAndPath("test", "storage_worker"));
        ProfessionRegistry.INSTANCE.register(job);
        try {
            assertFalse(enable.apply(village, owner));
            when(job.isValidWorkZone(zone)).thenReturn(true);
            assertFalse(enable.apply(village, UUID.randomUUID()));
            assertTrue(enable.apply(village, owner));
            assertEquals(1, zone.getConfiguration(key));
            assertFalse(enable.apply(village, owner));
            assertTrue(new AdjustZoneSetting(villageId, zoneId, key, -1).apply(village, owner));
            assertEquals(0, zone.getConfiguration(key));
        } finally {
            ProfessionRegistry.INSTANCE.getProfessions().remove(job);
        }
    }

    @Test
    void rejectsUnauthorizedInvalidAndUnsupportedChanges() {
        AdjustZoneSetting minus = new AdjustZoneSetting(villageId, zoneId, Pen.BREEDING_LIMIT, -1);
        assertFalse(minus.apply(village, UUID.randomUUID()));
        assertFalse(new AdjustZoneSetting(villageId, zoneId, Pen.ID, -1).apply(village, owner));
        assertFalse(new AdjustZoneSetting(villageId, zoneId, Pen.BREEDING_LIMIT, -2).apply(village, owner));
        assertFalse(new AdjustZoneSetting(villageId, zoneId, Pen.BREEDING_LIMIT, 1).apply(village, owner));
        assertFalse(new AdjustZoneSetting(villageId, UUID.randomUUID(), Pen.BREEDING_LIMIT, -1).apply(village, owner));
        assertEquals(4, zone.getConfiguration(Pen.BREEDING_LIMIT));
    }
}
