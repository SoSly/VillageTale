package org.sosly.villagetale.zone;

import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.capability.village.VillageCapability;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.shape.Point;
import org.sosly.villagetale.zone.type.MineEntrance;
import org.sosly.villagetale.zone.type.Mineshaft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MineZoneTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        ZoneRegistry.INSTANCE.register(MineEntrance.ID, MineEntrance::new);
        ZoneRegistry.INSTANCE.register(Mineshaft.ID, Mineshaft::new);
    }

    @Test
    void settingsArePerEntranceAndLockedAfterStarting() {
        Level level = mock(Level.class);
        when(level.getMinBuildHeight()).thenReturn(-64);
        when(level.getMaxBuildHeight()).thenReturn(320);
        MineEntrance mine = (MineEntrance) ZoneRegistry.INSTANCE.type(MineEntrance.ID);
        Zone entrance = new Zone(level, UUID.randomUUID(), null, 1, new Point(BlockPos.ZERO), mine);
        assertEquals(-53, entrance.getConfiguration(MineEntrance.Y_LEVEL));
        assertFalse(entrance.setConfiguration(MineEntrance.Y_LEVEL, 320));
        assertTrue(entrance.setConfiguration(MineEntrance.Y_LEVEL, -64));
        assertTrue(entrance.setConfiguration(MineEntrance.DIRECTION, 2));
        assertTrue(entrance.setConfiguration(MineEntrance.WOOD, 7));
        mine.lock();
        Zone restored = new Zone(null);
        restored.deserializeNBT(null, entrance.serializeNBT());
        assertEquals(7, restored.getConfiguration(MineEntrance.WOOD));
        assertEquals(2, restored.getConfiguration(MineEntrance.DIRECTION));
        assertEquals(-64, restored.getConfiguration(MineEntrance.Y_LEVEL));
        assertFalse(restored.setConfiguration(MineEntrance.WOOD, 1));
        assertFalse(((MineEntrance) ZoneRegistry.INSTANCE.type(MineEntrance.ID)).isLocked());
    }

    @Test
    void shaftsPersistButAreNotExposedToTheLedger() {
        VillageCapability village = new VillageCapability();
        village.setUUID(UUID.randomUUID());
        village.setChunk(mock(LevelChunk.class));
        village.setName("Test");
        UUID entrance = UUID.randomUUID();
        Mineshaft shaft = new Mineshaft(entrance, entrance, 0, Direction.NORTH, true);
        shaft.descend(Direction.WEST);
        shaft.finish();
        village.addZone(new Zone(null, UUID.randomUUID(), village, 0, new Box(new AABB(0, 0, 0, 16, 5, 16)), shaft));
        VillageCapability restored = new VillageCapability();
        restored.deserializeNBT(village.serializeNBT());
        Mineshaft loaded = (Mineshaft) restored.getZones().get(0).getType();
        assertEquals(entrance, loaded.entrance());
        assertEquals(Mineshaft.STANDARD, loaded.structure());
        assertEquals(Direction.NORTH, loaded.travel());
        assertEquals(Direction.WEST, loaded.exit());
        assertTrue(loaded.complete());
        assertTrue(village.serializeForLedger().getList("zones", 10).isEmpty());
    }
}
