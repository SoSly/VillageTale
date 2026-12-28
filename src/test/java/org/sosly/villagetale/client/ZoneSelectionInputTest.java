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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.client.ZoneCreationManager.CreationMode;
import org.sosly.villagetale.data.LedgerDetails;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.item.LedgerItem;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.shape.Cylinder;
import org.sosly.villagetale.zone.shape.Point;
import org.sosly.villagetale.zone.shape.Route;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ZoneSelectionInputTest {
    private final ZoneCreationManager manager = ZoneCreationManager.getInstance();
    private final List<IZoneShape> selections = new ArrayList<>();
    private final UUID id = UUID.randomUUID();
    private MockedStatic<Minecraft> client;
    private Minecraft mc;

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void setUp() {
        client = mockStatic(Minecraft.class);
        mc = mock(Minecraft.class);
        client.when(Minecraft::getInstance).thenReturn(mc);
        mc.player = mock(LocalPlayer.class);
        mc.level = mock(ClientLevel.class);
        when(mc.player.level()).thenReturn(mc.level);
        when(mc.level.dimension()).thenReturn(Level.OVERWORLD);
        when(mc.level.getWorldBorder()).thenReturn(new WorldBorder());
        when(mc.player.chunkPosition()).thenReturn(new ChunkPos(0, 0));
        ItemStack stack = mock(ItemStack.class);
        CompoundTag tag = new CompoundTag();
        tag.putUUID("VillageUUID", id);
        when(stack.getItem()).thenReturn(mock(LedgerItem.class));
        when(stack.hasTag()).thenReturn(true);
        when(stack.getTag()).thenReturn(tag);
        when(mc.player.getMainHandItem()).thenReturn(stack);
        VillageInfo info = new VillageInfo(id, BlockPos.ZERO, new ChunkPos(0, 0), "Oak", 1);
        VillageDataManager.getInstance().setDetails(new LedgerDetails(info, Level.OVERWORLD.location(), new CompoundTag()));
    }

    @AfterEach
    void tearDown() {
        manager.cancel();
        VillageDataManager.getInstance().clear();
        client.close();
    }

    @Test
    void bothBoxClicksConsumeUseBeforeTheNewZoneFormOpens() {
        InteractionKeyMappingTriggered last = use();
        manager.start(id, CreationMode.BOX_FIRST_CORNER, shape -> {
            verify(last).setCanceled(true);
            selections.add(shape);
        });
        click(BlockPos.ZERO);
        assertTrue(selections.isEmpty());
        mc.hitResult = block(new BlockPos(3, 2, 1));
        ClientEventHandler.onZoneSelection(last);
        assertFalse(manager.isActive());
        assertEquals(1, selections.size());
        assertEquals(Box.ID, selections.get(0).getID());
        assertEquals(new AABB(0, 0, 0, 4, 3, 2), selections.get(0).getBounds());
        InteractionKeyMappingTriggered normal = use();
        ClientEventHandler.onZoneSelection(normal);
        verify(normal, never()).setCanceled(true);
    }

    @Test
    void pointCylinderAndRouteAlsoConsumeTheirFinalClicks() {
        manager.start(id, CreationMode.POINT, selections::add);
        click(BlockPos.ZERO);
        manager.start(id, CreationMode.CYLINDER_CENTER, selections::add);
        click(BlockPos.ZERO);
        click(BlockPos.ZERO.east());
        manager.start(id, CreationMode.ROUTE_WAYPOINTS, selections::add);
        click(BlockPos.ZERO);
        click(BlockPos.ZERO.above());
        click(BlockPos.ZERO);
        assertTrue(manager.isActive());
        click(BlockPos.ZERO);
        assertEquals(List.of(Point.ID, Cylinder.ID, Route.ID), selections.stream().map(IZoneShape::getID).toList());
        assertEquals(List.of(BlockPos.ZERO, BlockPos.ZERO.above(), BlockPos.ZERO), ((Route) selections.get(2)).getPath());
        assertFalse(manager.isActive());
    }

    @Test
    void sneakUseCancelsEveryShapeEvenWhenLookingAtAir() {
        for (CreationMode mode : List.of(CreationMode.POINT, CreationMode.BOX_FIRST_CORNER,
                CreationMode.CYLINDER_CENTER, CreationMode.ROUTE_WAYPOINTS)) {
            manager.start(id, mode, selections::add);
            if (mode != CreationMode.POINT) {
                manager.handleClick(BlockPos.ZERO);
            }
            when(mc.player.isShiftKeyDown()).thenReturn(true);
            mc.hitResult = BlockHitResult.miss(Vec3.ZERO, Direction.UP, BlockPos.ZERO);
            InteractionKeyMappingTriggered cancel = use();
            ClientEventHandler.onZoneSelection(cancel);
            verify(cancel).setCanceled(true);
            assertFalse(manager.isActive());
            assertTrue(selections.isEmpty());
        }
    }

    @Test
    void sneakUseOnTheLastWaypointCancelsInsteadOfFinishing() {
        manager.start(id, CreationMode.ROUTE_WAYPOINTS, selections::add);
        click(BlockPos.ZERO);
        when(mc.player.isShiftKeyDown()).thenReturn(true);
        click(BlockPos.ZERO);
        assertFalse(manager.isActive());
        assertTrue(selections.isEmpty());
    }

    @Test
    void switchingSlotsAndSurveyingWithoutAHeldLedgerPreserveSelection() {
        manager.start(id, CreationMode.BOX_FIRST_CORNER, selections::add);
        click(BlockPos.ZERO);
        when(mc.player.getMainHandItem()).thenReturn(ItemStack.EMPTY);
        click(BlockPos.ZERO.east());
        manager.start(id, CreationMode.POINT, selections::add);
        click(BlockPos.ZERO);
        assertEquals(List.of(Box.ID, Point.ID), selections.stream().map(IZoneShape::getID).toList());
    }

    @Test
    void missesAndAttacksDoNotSelectBlocks() {
        manager.start(id, CreationMode.POINT, selections::add);
        mc.hitResult = BlockHitResult.miss(Vec3.ZERO, Direction.UP, BlockPos.ZERO);
        InteractionKeyMappingTriggered miss = use();
        ClientEventHandler.onZoneSelection(miss);
        verify(miss, never()).setCanceled(true);
        mc.hitResult = block(BlockPos.ZERO);
        InteractionKeyMappingTriggered attack = use();
        when(attack.isUseItem()).thenReturn(false);
        ClientEventHandler.onZoneSelection(attack);
        verify(attack, never()).setCanceled(true);
        assertTrue(manager.isActive());
        assertTrue(selections.isEmpty());
    }

    private void click(BlockPos pos) {
        mc.hitResult = block(pos);
        InteractionKeyMappingTriggered event = use();
        ClientEventHandler.onZoneSelection(event);
        verify(event).setCanceled(true);
    }

    private BlockHitResult block(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
    }

    private InteractionKeyMappingTriggered use() {
        InteractionKeyMappingTriggered event = mock(InteractionKeyMappingTriggered.class);
        when(event.isUseItem()).thenReturn(true);
        when(event.getHand()).thenReturn(InteractionHand.MAIN_HAND);
        return event;
    }
}
