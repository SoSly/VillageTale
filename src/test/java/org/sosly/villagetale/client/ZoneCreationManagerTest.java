package org.sosly.villagetale.client;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.client.ZoneCreationManager.CreationMode;
import org.sosly.villagetale.data.LedgerDetails;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.shape.Cylinder;
import org.sosly.villagetale.zone.shape.Point;
import org.sosly.villagetale.zone.shape.Route;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class ZoneCreationManagerTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void replanAdjustsExistingBoundsWithoutMutatingTheOriginal() {
        ZoneCreationManager manager = ZoneCreationManager.getInstance();
        List<IZoneShape> selections = new ArrayList<>();
        LevelHeightAccessor level = LevelHeightAccessor.create(-64, 384);
        for (IZoneShape shape : List.of(new Box(new AABB(BlockPos.ZERO)), new Cylinder(BlockPos.ZERO, 2, 3))) {
            AABB bounds = shape.getBounds();
            manager.replan(UUID.randomUUID(), shape, selections::add);
            assertEquals(CreationMode.ADJUSTING, manager.getMode());
            assertEquals(bounds, manager.getPreviewShape(null).getBounds());
            manager.getAdjustment().scroll(new ZoneAdjustment.Target(Direction.UP, true), 1, level);
            assertEquals(bounds, shape.getBounds());
            manager.confirm();
            assertEquals(bounds.setMaxY(bounds.maxY + 1), selections.remove(0).getBounds());
            assertNull(manager.getAdjustment());
        }
    }

    @Test
    void replanKeepsPointAndRouteReferencesSeparateFromSelections() {
        ZoneCreationManager manager = ZoneCreationManager.getInstance();
        UUID village = UUID.randomUUID();
        List<IZoneShape> selections = new ArrayList<>();
        Point point = new Point(BlockPos.ZERO);
        manager.replan(village, point, selections::add);
        assertEquals(point, manager.getReference());
        manager.handleClick(BlockPos.ZERO.north());
        assertEquals(BlockPos.ZERO.north(), selections.remove(0).getStartPosition());
        assertNull(manager.getReference());

        Route route = new Route();
        route.addPoint(BlockPos.ZERO);
        manager.replan(village, route, selections::add);
        manager.handleClick(BlockPos.ZERO.east());
        manager.cancel();
        assertNull(manager.getReference());
        assertTrue(selections.isEmpty());
        manager.replan(village, route, selections::add);
        assertEquals(route, manager.getReference());
        manager.handleClick(BlockPos.ZERO.west());
        manager.handleClick(BlockPos.ZERO.west());
        assertEquals(List.of(BlockPos.ZERO.west()), ((Route) selections.get(0)).getPath());
        assertEquals(List.of(BlockPos.ZERO), route.getPath());
        assertNull(manager.getReference());
    }

    @Test
    void leavingTheVillageDiscardsTheSelectionRatherThanPausing() {
        ZoneCreationManager manager = ZoneCreationManager.getInstance();
        VillageDataManager data = VillageDataManager.getInstance();
        UUID id = UUID.randomUUID();
        VillageInfo village = new VillageInfo(id, BlockPos.ZERO, new ChunkPos(0, 0), "Oak", 1);
        List<IZoneShape> selections = new ArrayList<>();
        try (MockedStatic<Minecraft> client = mockStatic(Minecraft.class)) {
            Minecraft mc = mock(Minecraft.class);
            client.when(Minecraft::getInstance).thenReturn(mc);
            mc.player = mock(LocalPlayer.class);
            mc.level = mock(ClientLevel.class);
            when(mc.player.level()).thenReturn(mc.level);
            when(mc.level.dimension()).thenReturn(Level.OVERWORLD);
            when(mc.player.chunkPosition()).thenReturn(new ChunkPos(2, 0));
            data.setDetails(new LedgerDetails(village, Level.OVERWORLD.location(), new CompoundTag()));
            for (CreationMode mode : List.of(CreationMode.BOX_FIRST_CORNER, CreationMode.CYLINDER_CENTER, CreationMode.ROUTE_WAYPOINTS)) {
                manager.start(id, mode, selections::add);
                manager.handleClick(BlockPos.ZERO);
                if (mode != CreationMode.ROUTE_WAYPOINTS) {
                    manager.handleClick(BlockPos.ZERO.east());
                    assertEquals(CreationMode.ADJUSTING, manager.getMode());
                }
                ClientEventHandler.onClientTick(new TickEvent.ClientTickEvent(TickEvent.Phase.END));
                assertFalse(manager.isActive());
                assertNull(manager.getPreviewShape(Vec3.ZERO));
                assertFalse(manager.handleClick(BlockPos.ZERO.above()));
            }
            assertTrue(selections.isEmpty());
            manager.start(id, CreationMode.ROUTE_WAYPOINTS, selections::add);
            manager.handleClick(BlockPos.ZERO.above());
            manager.handleClick(BlockPos.ZERO.above());
            assertEquals(List.of(BlockPos.ZERO.above()), ((Route) selections.get(0)).getPath());
        } finally {
            data.clear();
        }
    }
}
