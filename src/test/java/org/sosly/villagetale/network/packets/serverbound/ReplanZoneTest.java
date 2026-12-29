package org.sosly.villagetale.network.packets.serverbound;

import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.api.IZoneType;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.network.packets.clientbound.ZoneBoundary;
import org.sosly.villagetale.profession.professions.Herder;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.ZoneRegistry;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.shape.Cylinder;
import org.sosly.villagetale.zone.shape.Point;
import org.sosly.villagetale.zone.shape.Route;
import org.sosly.villagetale.zone.type.MineEntrance;
import org.sosly.villagetale.zone.type.Mineshaft;
import org.sosly.villagetale.zone.type.Pen;
import org.sosly.villagetale.zone.type.Storage;
import org.sosly.villagetale.zone.type.TownHall;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReplanZoneTest {
    private final UUID villageId = UUID.randomUUID();
    private final UUID zoneId = UUID.randomUUID();
    private final VillageInfo info = new VillageInfo(villageId, BlockPos.ZERO, new ChunkPos(0, 0), "Oak", 1);
    private final LevelHeightAccessor level = LevelHeightAccessor.create(-64, 384);
    private final IVillageCapability village = mock(IVillageCapability.class);

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        ZoneRegistry.INSTANCE.register(Pen.ID, new Pen());
    }

    private Zone zone(IZoneShape shape, IZoneType type) {
        Zone zone = new Zone(null, zoneId, village, 1, shape, type);
        zone.setName("Meadow");
        when(village.getUUID()).thenReturn(villageId);
        when(village.getZones()).thenReturn(List.of(zone));
        return zone;
    }

    private boolean replan(IZoneShape selection) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            ReplanZone.encode(new ReplanZone(villageId, zoneId, selection.serializeNBT()), buffer);
            return ReplanZone.decode(buffer).apply(village, info, level).isEmpty();
        } finally {
            buffer.release();
        }
    }

    @Test
    void resizingClampsLimitsAndPreservesIdentityFiltersAndAssignmentsThroughReload() {
        Box original = new Box(new AABB(0, 0, 0, 5, 3, 5));
        Zone pen = zone(original, new Pen());
        UUID worker = UUID.randomUUID();
        when(village.getResidents()).thenReturn(Map.of(worker, new Resident(worker, "Robin", Herder.ID, null, zoneId)));
        pen.setFilter(List.of(new ItemStack(Items.WHEAT)));
        pen.setEntityTypeFilter(Set.of(new ResourceLocation("minecraft:cow")));
        assertTrue(pen.setConfiguration(Pen.BREEDING_LIMIT, 3));
        assertTrue(pen.setConfiguration(Pen.CULLING_LIMIT, 20));
        assertFalse(replan(new Box(new AABB(-2, 1, -2, 0, 1, 0))));
        assertSame(original, pen.getShape());
        Box smaller = new Box(new AABB(-2, 1, -2, 0, 3, 0));
        assertTrue(replan(smaller));
        assertSame(pen, village.getZones().get(0));
        Zone restored = new Zone(null);
        CompoundTag saved = pen.serializeNBT();
        assertFalse(saved.contains("villagers"));
        restored.deserializeNBT(village, saved);
        assertEquals(zoneId, restored.getUUID());
        assertEquals("Meadow", restored.getName());
        assertEquals(Pen.ID, restored.getType().getID());
        assertEquals(Box.ID, restored.getShape().getID());
        assertEquals(smaller.getBounds(), restored.getShape().getBounds());
        assertEquals(List.of(worker), restored.getAssignedVillagers());
        assertEquals(Items.WHEAT, restored.getFilter().get(0).getItem());
        assertEquals(pen.getEntityTypeFilter(), restored.getEntityTypeFilter());
        assertEquals(3, restored.getConfiguration(Pen.BREEDING_LIMIT));
        assertEquals(4, restored.getConfiguration(Pen.CULLING_LIMIT));
        assertTrue(replan(original));
        assertEquals(4, pen.getConfiguration(Pen.CULLING_LIMIT));
    }

    @Test
    void replanningAfterReloadMarksTheChunkAndUpdatesTheBoundary() {
        Zone pen = zone(new Point(BlockPos.ZERO), new Pen());
        Zone restored = new Zone(null);
        restored.deserializeNBT(village, pen.serializeNBT());
        when(village.getZones()).thenReturn(List.of(restored));
        LevelChunk chunk = mock(LevelChunk.class);
        ServerLevel server = mock(ServerLevel.class);
        when(village.getChunk()).thenReturn(chunk);
        when(chunk.getLevel()).thenReturn(server);
        when(server.dimension()).thenReturn(Level.OVERWORLD);
        try (MockedStatic<ZoneBoundary> boundary = mockStatic(ZoneBoundary.class)) {
            assertTrue(replan(new Point(BlockPos.ZERO.east())));
            verify(chunk).setUnsaved(true);
            boundary.verify(() -> ZoneBoundary.sendToDimension(Level.OVERWORLD, zoneId, villageId, restored.getShape()));
        }
    }

    @Test
    void lockedEntranceCanMoveWithoutChangingSettingsLock() {
        MineEntrance mine = new MineEntrance();
        mine.lock();
        Zone entrance = zone(new Point(BlockPos.ZERO), mine);
        assertTrue(replan(new Point(BlockPos.ZERO.east())));
        assertEquals(BlockPos.ZERO.east(), entrance.getStartPosition());
        assertTrue(mine.isLocked());
    }

    @Test
    void rejectsProtectedZonesAndInvalidSelectionsWithoutChangingTheOriginal() {
        Point original = new Point(BlockPos.ZERO);
        for (IZoneType type : List.of(new TownHall(), new Mineshaft())) {
            Zone protectedZone = zone(original, type);
            assertFalse(replan(new Point(BlockPos.ZERO.east())));
            assertSame(original, protectedZone.getShape());
        }
        Zone storage = zone(original, new Storage());
        CompoundTag before = storage.serializeNBT();
        assertFalse(replan(new Box(new AABB(BlockPos.ZERO))));
        assertFalse(replan(new Point(new BlockPos(32, 0, 0))));
        assertFalse(replan(new Point(new BlockPos(0, 320, 0))));
        assertFalse(replan(new Point(new BlockPos(0, -65, 0))));
        assertTrue(new ReplanZone(villageId, zoneId, new CompoundTag()).apply(village, info, level).isPresent());
        assertTrue(new ReplanZone(villageId, UUID.randomUUID(), original.serializeNBT()).apply(village, info, level).isPresent());
        assertEquals(before, storage.serializeNBT());
    }

    @Test
    void cylinderCanResizeButNotShiftItsHorizontalCenter() {
        Zone pen = zone(new Cylinder(BlockPos.ZERO, 1, 1), new Pen());
        assertFalse(replan(new Cylinder(BlockPos.ZERO, 0, 1)));
        assertFalse(replan(new Cylinder(BlockPos.ZERO, 1, -1)));
        assertFalse(replan(new Cylinder(BlockPos.ZERO.east(), 1, 2)));
        Cylinder larger = new Cylinder(BlockPos.ZERO.below(), 3, 4);
        assertTrue(replan(larger));
        assertEquals(larger.getBounds(), pen.getShape().getBounds());
        assertEquals(5, pen.getConfiguration(Pen.BREEDING_LIMIT));
    }

    @Test
    void onlyNonemptyRoutesCanReplaceTheOriginal() {
        Route original = new Route();
        original.addPoint(BlockPos.ZERO);
        Zone zone = zone(original, new Storage());
        Route route = new Route();
        assertFalse(replan(route));
        assertSame(original, zone.getShape());
        route.addPoint(BlockPos.ZERO.east());
        route.addPoint(BlockPos.ZERO.west());
        assertTrue(replan(route));
        assertEquals(route.getPath(), ((Route) zone.getShape()).getPath());
    }
}
