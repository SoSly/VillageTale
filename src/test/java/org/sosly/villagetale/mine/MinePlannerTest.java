package org.sosly.villagetale.mine;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.shape.Point;
import org.sosly.villagetale.zone.type.MineEntrance;
import org.sosly.villagetale.zone.type.Mineshaft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

class MinePlannerTest {
    private final List<IVillageZone> rooms = new ArrayList<>();
    private final Map<BlockPos, BlockState> blocks = new HashMap<>();
    private final ServerLevel level = mock(ServerLevel.class, withSettings().stubOnly());
    private final IVillageCapability village = mock(IVillageCapability.class);
    private final BlockPos anchor = MineLayout.top(BlockPos.ZERO, Direction.NORTH);
    private final Zone entrance = new Zone(null, UUID.randomUUID(), null, 0, new Point(anchor), new MineEntrance());

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void setUp() throws IOException {
        StructureTemplateManager templates = mock(StructureTemplateManager.class);
        when(level.getStructureManager()).thenReturn(templates);
        when(templates.get(Mineshaft.STANDARD)).thenReturn(Optional.of(MineLayoutTest.load(Mineshaft.STANDARD)));
        when(templates.get(MineLayout.STAIRS)).thenReturn(Optional.of(MineLayoutTest.load(MineLayout.STAIRS)));
        when(level.getMinBuildHeight()).thenReturn(-64);
        when(level.getMaxBuildHeight()).thenReturn(320);
        when(level.getRandom()).thenReturn(RandomSource.create(1));
        when(level.hasChunkAt(any())).thenReturn(true);
        when(level.getBlockState(any())).thenAnswer(call -> blocks.getOrDefault(call.getArgument(0), Blocks.STONE.defaultBlockState()));
        when(village.getZones()).thenReturn(rooms);
        when(village.getChunk()).thenReturn(mock(LevelChunk.class));
        doAnswer(call -> rooms.add(call.getArgument(0))).when(village).addZone(any());
        entrance.getType().initialize(level, entrance.getShape());
    }

    private MinePlanner.Assignment assign(int radius) {
        VillageInfo info = new VillageInfo(UUID.randomUUID(), anchor, new ChunkPos(anchor), "Town", radius);
        return new MinePlanner(level, info, village, entrance).assign();
    }

    @Test
    void refusesUnsafeEntranceWithoutLockingOrMovingIt() {
        blocks.put(anchor.below(), Blocks.WATER.defaultBlockState());
        assertEquals("water", assign(1).reason());
        blocks.put(anchor.below(), Blocks.LAVA.defaultBlockState());
        assertEquals("lava", assign(1).reason());
        blocks.put(anchor.below(), Blocks.SCULK.defaultBlockState());
        assertEquals("sculk", assign(1).reason());
        blocks.clear();
        BlockPos stair = anchor.relative(Direction.NORTH).below();
        blocks.put(stair, Blocks.AIR.defaultBlockState());
        when(level.canSeeSky(stair)).thenReturn(true);
        assertEquals("stair_gap", assign(1).reason());
        assertTrue(rooms.isEmpty());
        assertFalse(((MineEntrance) entrance.getType()).isLocked());
    }

    @Test
    void surfaceAirDoesNotEnlargeASmallPocketBelowTheEntrance() {
        BlockPos pocket = new BlockPos(0, anchor.getY() - 1, 0);
        blocks.put(pocket, Blocks.AIR.defaultBlockState());
        for (int i = 0; i < 16; i++) {
            blocks.put(pocket.above().west(i), Blocks.AIR.defaultBlockState());
        }
        assertEquals("working", assign(1).reason());
    }

    @Test
    void skyVisibleAirDoesNotStartACaveSearch() {
        BlockPos edge = new BlockPos(0, anchor.getY() - 1, 0);
        for (int i = 0; i <= 17; i++) {
            blocks.put(edge.west(i), Blocks.AIR.defaultBlockState());
        }
        when(level.canSeeSky(edge)).thenReturn(true);
        assertEquals("working", assign(1).reason());
    }

    @Test
    void skyVisibleAirDoesNotConnectASmallPocketToACave() {
        BlockPos edge = new BlockPos(0, anchor.getY() - 1, 0);
        for (int i = 0; i <= 18; i++) {
            blocks.put(edge.west(i), Blocks.AIR.defaultBlockState());
        }
        assertEquals("cave", assign(1).reason());
        when(level.canSeeSky(edge.west())).thenReturn(true);
        assertEquals("working", assign(1).reason());
    }

    @Test
    void surfaceStairMustStillBeSolidEvenWhenConnectedToOpenSky() {
        for (int i = 0; i <= 16; i++) {
            blocks.put(anchor.above(i), Blocks.AIR.defaultBlockState());
        }
        assertEquals("stair_gap", assign(1).reason());
        assertTrue(rooms.isEmpty());
    }

    @Test
    void plansTheNextDescentBeforeFinishingAndOnlyAdvancesOnExactMatch() {
        blocks.put(new BlockPos(5, 2, 5), Blocks.CAVE_AIR.defaultBlockState());
        IVillageZone room = assign(0).room();
        assertEquals(2, rooms.size());
        Mineshaft first = (Mineshaft) room.getType();
        assertEquals(first.exit(), ((Mineshaft) rooms.get(1).getType()).travel());
        assertEquals(BlockPos.ZERO.below(5), MineLayout.origin(rooms.get(1)));
        assertFalse(entrance.setConfiguration(MineEntrance.DIRECTION, 1));
        var plan = first.layout().plan();
        plan.positions().forEach(pos -> blocks.put(pos, plan.expected(pos)));
        blocks.remove(anchor);
        assertEquals(room, assign(0).room());
        assertFalse(first.complete());
        blocks.put(anchor, plan.expected(anchor));
        assertEquals("complete", assign(0).reason());
        assertTrue(first.complete());
        assertEquals(rooms.get(1), assign(0).room());
    }

    @Test
    void unsafeDescentFallsBackSidewaysWithoutLeavingVillage() {
        blocks.put(BlockPos.ZERO.below(), Blocks.SCULK_CATALYST.defaultBlockState());
        assign(1);
        assertEquals(2, rooms.size());
        assertNull(((Mineshaft) rooms.get(0).getType()).exit());
        assertFalse(((Mineshaft) rooms.get(1).getType()).descending());
        assertEquals(0, MineLayout.origin(rooms.get(1)).getY());
    }

    @Test
    void exhaustedMineResumesWhenLandBecomesAvailable() {
        entrance.setConfiguration(MineEntrance.Y_LEVEL, 0);
        Mineshaft shaft = (Mineshaft) assign(0).room().getType();
        assertEquals(1, rooms.size());
        var plan = shaft.layout().plan();
        plan.positions().forEach(pos -> blocks.put(pos, plan.expected(pos)));
        assertEquals("exhausted", assign(0).reason());
        assertEquals("exhausted", assign(0).reason());
        assertEquals("working", assign(1).reason());
        assertTrue(rooms.size() > 1);
    }
}
