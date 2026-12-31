package org.sosly.villagetale.mine;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.structure.StructurePlan;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.type.MineEntrance;
import org.sosly.villagetale.zone.type.Mineshaft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MineLayoutTest {
    private static StructureTemplate chamber;
    private static StructureTemplate stairs;

    @BeforeAll
    static void bootstrap() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        chamber = load(Mineshaft.STANDARD);
        stairs = load(MineLayout.STAIRS);
    }

    static StructureTemplate load(ResourceLocation id) throws IOException {
        StructureTemplate template = new StructureTemplate();
        try (InputStream stream = MineLayoutTest.class.getResourceAsStream("/data/villagetale/structure/" + id.getPath() + ".nbt")) {
            template.load(BuiltInRegistries.BLOCK.asLookup(), NbtIo.readCompressed(stream, NbtAccounter.unlimitedHeap()));
        }
        return template;
    }

    @Test
    void topStairAtAnchorConnectsToBottomInEveryDirection() {
        BlockPos anchor = new BlockPos(-42, 71, 22);
        for (Direction travel : MineEntrance.DIRECTIONS) {
            BlockPos origin = anchor.subtract(MineLayout.top(BlockPos.ZERO, travel));
            StructurePlan plan = layout(origin, travel, null, 0, "spruce").plan();
            for (int i = 0; i < 5; i++) {
                BlockPos step = anchor.relative(travel, i).below(i);
                assertTrue(plan.expected(step).is(Blocks.SPRUCE_STAIRS));
                assertEquals(travel.getOpposite(), plan.expected(step).getValue(StairBlock.FACING));
            }
            assertTrue(plan.expected(anchor.relative(travel, 3)).isAir());
            assertTrue(plan.expected(origin.offset(3, 1, 3)).is(Blocks.SPRUCE_LOG));
            assertTrue(plan.expected(origin.offset(7, 0, 0)).is(Blocks.SPRUCE_PLANKS));
            assertTrue(plan.expected(origin.offset(7, 0, 7)).isAir());
        }
    }

    @Test
    void stackedOverlaysOnlyModifyTheirOwnChamber() {
        for (Direction in : MineEntrance.DIRECTIONS) {
            for (Direction out : MineEntrance.DIRECTIONS) {
                MineLayout room = layout(BlockPos.ZERO, in, out, 1, "bamboo");
                BlockPos top = MineLayout.top(BlockPos.ZERO.below(5), out);
                assertTrue(room.plan().expected(top).is(Blocks.BAMBOO_STAIRS));
                assertTrue(room.plan().expected(top.relative(out, 4)).is(Blocks.BAMBOO_PLANKS));
                assertTrue(room.plan().expected(new BlockPos(3, 2, 3)).is(Blocks.BAMBOO_BLOCK));
                int size = 0;
                for (BlockPos p : room.plan().positions()) {
                    assertTrue(p.getY() >= 0 && p.getY() < 5);
                    size++;
                }
                assertEquals(1280, size);
            }
        }
    }

    @Test
    void pocketSearchCountsConnectedBlocksOutsideChamberOnly() {
        LevelReader level = mock(LevelReader.class);
        when(level.hasChunkAt(any())).thenReturn(true);
        when(level.getBlockState(any())).thenAnswer(call -> {
            BlockPos pos = call.getArgument(0);
            return pos.getY() == 0 && pos.getZ() == 0 && pos.getX() > -16 && pos.getX() <= 0
                    ? Blocks.CAVE_AIR.defaultBlockState() : Blocks.STONE.defaultBlockState();
        });
        assertFalse(MineSurvey.largePocket(level, BlockPos.ZERO, new HashSet<>(), 1));
        when(level.getBlockState(BlockPos.ZERO.west(16))).thenReturn(Blocks.AIR.defaultBlockState());
        assertTrue(MineSurvey.largePocket(level, BlockPos.ZERO, new HashSet<>(), 1));
    }

    private MineLayout layout(BlockPos origin, Direction in, Direction out, int sequence, String wood) {
        Mineshaft shaft = new Mineshaft(UUID.randomUUID(), UUID.randomUUID(), sequence, in, true);
        shaft.descend(out);
        Zone zone = new Zone(null, UUID.randomUUID(), null, 0, new Box(MineLayout.bounds(origin)), shaft);
        return new MineLayout(chamber, stairs, zone, wood);
    }
}
