package org.sosly.villagetale.zone;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.api.ZoneSetting;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.shape.Cylinder;
import org.sosly.villagetale.zone.shape.Point;
import org.sosly.villagetale.zone.shape.Route;
import org.sosly.villagetale.zone.type.Pen;
import org.sosly.villagetale.zone.type.Storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZoneConfigurationTest {
    private final Pen type = new Pen();

    @Test
    void settingsAreIndependentAndPersistPerZone() {
        ZoneRegistry.INSTANCE.register(Pen.ID, type);
        Box shape = new Box(new AABB(-2, 10, 0, 3, 20, 5));
        Zone first = pen(shape);
        Zone second = pen(shape);
        assertTrue(first.setConfiguration(Pen.BREEDING_LIMIT, 1));
        assertTrue(first.setConfiguration(Pen.CULLING_LIMIT, 20));
        assertEquals(25, second.getConfiguration(Pen.BREEDING_LIMIT));
        assertEquals(25, second.getConfiguration(Pen.CULLING_LIMIT));

        Zone restored = new Zone(null);
        restored.deserializeNBT(null, first.serializeNBT());
        assertEquals(1, restored.getConfiguration(Pen.BREEDING_LIMIT));
        assertEquals(20, restored.getConfiguration(Pen.CULLING_LIMIT));
        restored.deserializeNBT(null, second.serializeNBT());
        assertEquals(25, restored.getConfiguration(Pen.BREEDING_LIMIT));
        assertEquals(25, restored.getConfiguration(Pen.CULLING_LIMIT));
    }

    @Test
    void localDepositsAreOptInPerWorkplaceAndSurviveReload() {
        ZoneRegistry.INSTANCE.register(Pen.ID, type);
        Zone first = pen(new Point(BlockPos.ZERO));
        Zone second = pen(new Point(BlockPos.ZERO.east()));
        var key = ZoneSetting.DEPOSIT_LOCALLY.id();
        assertEquals(0, first.getConfiguration(key));
        assertFalse(first.setConfiguration(key, 2));
        assertTrue(first.setConfiguration(key, 1));
        assertEquals(0, second.getConfiguration(key));
        Zone restored = new Zone(null);
        restored.deserializeNBT(null, first.serializeNBT());
        assertEquals(1, restored.getConfiguration(key));
        assertTrue(restored.setConfiguration(key, 0));
        assertEquals(0, restored.getConfiguration(key));
    }

    @Test
    void invalidValuesAndUnsupportedSettingsAreRejected() {
        Zone zone = pen(new Point(BlockPos.ZERO));
        assertFalse(zone.setConfiguration(Pen.BREEDING_LIMIT, 0));
        assertFalse(zone.setConfiguration(Pen.CULLING_LIMIT, 2));
        assertFalse(zone.setConfiguration(Storage.ID, 1));
        assertTrue(zone.setConfiguration(Pen.CULLING_LIMIT, 1));
        zone.setType(new Storage());
        assertFalse(zone.setConfiguration(Pen.CULLING_LIMIT, 1));
    }

    @Test
    void cylinderCountsDiscreteColumnsIncludingBothEdges() {
        Cylinder shape = new Cylinder(BlockPos.ZERO, 2, 7);
        Zone zone = pen(shape);
        assertEquals(13, zone.getConfiguration(Pen.BREEDING_LIMIT));
        assertTrue(shape.getBounds().contains(2.5, 6, 0.5));
        assertTrue(shape.getBounds().contains(0.5, 6, 2.5));
        assertFalse(zone.setConfiguration(Pen.BREEDING_LIMIT, 14));
    }

    @Test
    void routeCountsDistinctColumnsRegardlessOfHeight() {
        Route route = new Route();
        route.addPoint(BlockPos.ZERO);
        route.addPoint(BlockPos.ZERO.above());
        route.addPoint(BlockPos.ZERO.east());
        assertEquals(2, pen(route).getConfiguration(Pen.CULLING_LIMIT));
    }

    private Zone pen(IZoneShape shape) {
        Zone zone = new Zone(null, UUID.randomUUID(), null, 1, shape, type);
        zone.setName("Pen");
        return zone;
    }
}
