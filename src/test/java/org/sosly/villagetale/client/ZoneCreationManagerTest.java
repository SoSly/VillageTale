package org.sosly.villagetale.client;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.client.ZoneCreationManager.CreationMode;
import org.sosly.villagetale.data.LedgerDetails;
import org.sosly.villagetale.data.VillageInfo;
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
