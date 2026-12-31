package org.sosly.villagetale.zone;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.api.IProfession;
import org.sosly.villagetale.api.ZoneSetting;
import org.sosly.villagetale.capability.village.VillageCapability;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.data.TagKeys;
import org.sosly.villagetale.profession.ProfessionRegistry;
import org.sosly.villagetale.zone.VillageStorage.Use;
import org.sosly.villagetale.zone.shape.Point;
import org.sosly.villagetale.zone.type.Smithy;
import org.sosly.villagetale.zone.type.Storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VillageStorageTest {
    private final VillageCapability village = new VillageCapability();
    private final VillageStorage storage = village.getStorage();
    private final BlockPos left = new BlockPos(4, 0, 0);
    private final BlockPos right = left.east();
    private final Zone first = new Zone(null, UUID.randomUUID(), village, 1, new Point(left), new Smithy());
    private final Zone second = new Zone(null, UUID.randomUUID(), village, 2, new Point(right), new Smithy());
    private final Zone communal = new Zone(null, UUID.randomUUID(), village, 3, new Point(BlockPos.ZERO), new Storage());
    private final UUID worker = UUID.randomUUID();
    private final UUID colleague = UUID.randomUUID();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void workersShareOnlyTheirOwnWorkplaceAndDepositsAreOptIn() {
        village.addZone(first);
        village.addZone(second);
        village.addZone(communal);
        Resident resident = assign(worker, first);
        assign(colleague, first);
        assertEquals(List.of(first, communal), storage.zones(worker, BlockPos.ZERO, Use.RETRIEVE).toList());
        assertEquals(List.of(first, communal), storage.zones(colleague, BlockPos.ZERO, Use.RETRIEVE).toList());
        assertEquals(List.of(communal), storage.zones(worker, BlockPos.ZERO, Use.DEPOSIT).toList());
        first.setConfiguration(ZoneSetting.DEPOSIT_LOCALLY.id(), 1);
        assertEquals(List.of(first, communal), storage.zones(worker, BlockPos.ZERO, Use.DEPOSIT).toList());
        village.putResident(resident.withWorkplace(second.getUUID()));
        assertEquals(List.of(second, communal), storage.zones(worker, BlockPos.ZERO, Use.RETRIEVE).toList());
        village.putResident(resident.withWorkplace(null));
        assertEquals(List.of(communal), storage.zones(worker, BlockPos.ZERO, Use.RETRIEVE).toList());
    }

    @Test
    void eitherHalfGrantsAccessToOnePhysicalChestEvenAcrossZoneBoundaries() {
        ServerLevel level = mock(ServerLevel.class);
        ServerChunkCache source = mock(ServerChunkCache.class);
        LevelChunk chunk = mock(LevelChunk.class);
        when(level.getChunkSource()).thenReturn(source);
        when(source.getChunkNow(0, 0)).thenReturn(chunk);
        when(chunk.getBlockEntitiesPos()).thenReturn(Set.of(left, right));
        when(level.hasChunkAt(left)).thenReturn(true);
        when(level.hasChunkAt(right)).thenReturn(true);
        BlockState leftState = chest(ChestType.LEFT);
        BlockState rightState = chest(ChestType.RIGHT);
        when(level.getBlockState(left)).thenReturn(leftState);
        when(level.getBlockState(right)).thenReturn(rightState);
        village.addZone(second);
        assign(worker, second);
        assertEquals(Set.of(left), VillageStorage.containers(level, second));
        assertTrue(storage.accessible(level, worker, left, Use.RETRIEVE));
        assertFalse(storage.accessible(level, worker, left, Use.DEPOSIT));
        communal.setShape(new Point(left));
        village.addZone(communal);
        assertEquals(Set.of(left), VillageStorage.containers(level, communal));
        assertTrue(storage.accessible(level, worker, left, Use.DEPOSIT));
        assertTrue(storage.accessible(level, colleague, left, Use.RETRIEVE));
        when(chunk.getBlockEntitiesPos()).thenReturn(Set.of());
        assertTrue(VillageStorage.containers(level, second).isEmpty());
    }

    @Test
    void stockIncludesUnstaffedWorkplacesAndCountsOverlappingDoubleChestsOnlyOnce() {
        ServerLevel level = mock(ServerLevel.class);
        ServerChunkCache source = mock(ServerChunkCache.class);
        LevelChunk chunk = mock(LevelChunk.class);
        when(level.getChunkSource()).thenReturn(source);
        when(source.getChunkNow(0, 0)).thenReturn(chunk);
        when(chunk.getBlockEntitiesPos()).thenReturn(Set.of(left, right));
        when(level.hasChunkAt(left)).thenReturn(true);
        when(level.hasChunkAt(right)).thenReturn(true);
        BlockState leftState = chest(ChestType.LEFT);
        BlockState rightState = chest(ChestType.RIGHT);
        when(level.getBlockState(left)).thenReturn(leftState);
        when(level.getBlockState(right)).thenReturn(rightState);
        ChestBlockEntity a = mock(ChestBlockEntity.class);
        ChestBlockEntity b = mock(ChestBlockEntity.class);
        when(level.getBlockEntity(left)).thenReturn(a);
        when(level.getBlockEntity(right)).thenReturn(b);
        when(a.getContainerSize()).thenReturn(1);
        when(b.getContainerSize()).thenReturn(2);
        ItemStack damaged = new ItemStack(Items.IRON_PICKAXE);
        damaged.setDamageValue(70);
        when(a.getItem(0)).thenReturn(damaged);
        when(b.getItem(0)).thenReturn(new ItemStack(Items.IRON_PICKAXE));
        when(b.getItem(1)).thenReturn(new ItemStack(Items.WHEAT));
        ResourceLocation pickaxe = ResourceLocation.parse("minecraft:iron_pickaxe");
        village.addZone(second);
        IProfession job = mock(IProfession.class);
        when(job.getID()).thenReturn(ResourceLocation.parse("test:stock"));
        ProfessionRegistry.INSTANCE.register(job);
        try {
            assertTrue(storage.count(level, Set.of(pickaxe)).isEmpty());
            when(job.isValidWorkZone(second)).thenReturn(true);
            assertEquals(Map.of(pickaxe, 2L), storage.count(level, Set.of(pickaxe)));
            communal.setShape(new Point(left));
            village.addZone(communal);
            assertEquals(Map.of(pickaxe, 2L), storage.count(level, Set.of(pickaxe)));
        } finally {
            ProfessionRegistry.INSTANCE.getProfessions().remove(job);
        }
    }

    @Test
    void stockDoesNotLoadMissingChunksOrTheOtherHalfOfAChest() {
        ServerLevel level = mock(ServerLevel.class);
        ServerChunkCache source = mock(ServerChunkCache.class);
        when(level.getChunkSource()).thenReturn(source);
        village.addZone(communal);
        Set<ResourceLocation> items = Set.of(ResourceLocation.parse("minecraft:wheat"));
        assertTrue(storage.count(level, items).isEmpty());
        verify(level, never()).getBlockState(BlockPos.ZERO);
        LevelChunk chunk = mock(LevelChunk.class);
        when(source.getChunkNow(0, 0)).thenReturn(chunk);
        when(chunk.getBlockEntitiesPos()).thenReturn(Set.of(BlockPos.ZERO));
        BlockState state = chest(ChestType.RIGHT);
        when(level.getBlockState(BlockPos.ZERO)).thenReturn(state);
        assertTrue(storage.count(level, items).isEmpty());
        verify(level, never()).getBlockEntity(BlockPos.ZERO.west());
    }

    @Test
    void storageClaimsAreSharedAcrossZonesButIndependentOfWorkClaims() {
        assertTrue(first.claim(left, worker, 120, 0));
        assertTrue(storage.claim(left, colleague, 0));
        assertFalse(storage.claim(left, worker, 1));
        assertTrue(storage.claim(left, worker, 60));
        storage.release(left, colleague);
        assertFalse(storage.claim(left, colleague, 61));
        storage.release(left, worker);
        assertTrue(storage.claim(left, colleague, 62));
        assertFalse(first.claim(left, colleague, 120, 62));
    }

    private Resident assign(UUID id, Zone zone) {
        Resident resident = new Resident(id, "Worker", Smithy.ID, null, zone.getUUID());
        village.putResident(resident);
        return resident;
    }

    private BlockState chest(ChestType type) {
        BlockState state = mock(BlockState.class);
        when(state.is(TagKeys.STORAGE_CONTAINERS)).thenReturn(true);
        when(state.getBlock()).thenReturn(Blocks.CHEST);
        when(state.getValue(ChestBlock.TYPE)).thenReturn(type);
        when(state.getValue(ChestBlock.FACING)).thenReturn(Direction.NORTH);
        return state;
    }
}
