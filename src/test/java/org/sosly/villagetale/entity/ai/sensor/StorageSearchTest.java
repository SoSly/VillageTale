package org.sosly.villagetale.entity.ai.sensor;

import com.google.common.collect.ImmutableList;
import com.google.gson.JsonParser;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.RegistryObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.api.IProfession;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.data.WantedItem;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.VillagerInventory;
import org.sosly.villagetale.entity.ai.StorageSearch;
import org.sosly.villagetale.entity.ai.behavior.GoToNearestStorage;
import org.sosly.villagetale.helper.ItemMatcher;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.profession.professions.Miner;
import org.sosly.villagetale.zone.type.Farmland;
import org.sosly.villagetale.zone.type.Forest;
import org.sosly.villagetale.zone.type.Storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class StorageSearchTest {
    private static final List<RegistryObject<? extends MemoryModuleType<?>>> TEMPORARY_MEMORIES = new ArrayList<>();
    private static List<RegistryObject<? extends MemoryModuleType<?>>> memories;
    private final ServerLevel level = mock(ServerLevel.class);
    private final Villager villager = mock(Villager.class);
    private final IProfession profession = mock(IProfession.class);
    private final UUID villageId = UUID.randomUUID();
    private final WantedItem hoe = new WantedItem(Items.IRON_HOE, 1, 0);
    private final WantedItem seeds = new WantedItem(Items.WHEAT_SEEDS, 16, 0);
    private Brain<Villager> brain;

    @BeforeAll
    static void bootstrap() throws ReflectiveOperationException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        memories = List.of(MemoryModuleTypes.VILLAGE, MemoryModuleTypes.WANTED_ITEM, MemoryModuleTypes.FOUND_ITEM,
                MemoryModuleTypes.ALREADY_SCANNED_STORAGES, MemoryModuleTypes.COULD_NOT_FIND_ITEM,
                MemoryModuleTypes.BREAK_END, MemoryModuleTypes.ITEMS_TO_DEPOSIT);
        Field value = RegistryObject.class.getDeclaredField("value");
        value.setAccessible(true);
        for (var memory : memories) {
            if (!memory.isPresent()) {
                value.set(memory, new MemoryModuleType<>(Optional.empty()));
                TEMPORARY_MEMORIES.add(memory);
            }
        }
    }

    @AfterAll
    static void clearRegistrations() throws ReflectiveOperationException {
        Field value = RegistryObject.class.getDeclaredField("value");
        value.setAccessible(true);
        for (var memory : TEMPORARY_MEMORIES) {
            value.set(memory, null);
        }
        TEMPORARY_MEMORIES.clear();
    }

    @BeforeEach
    void setUp() {
        var types = ImmutableList.<MemoryModuleType<?>>builder().add(MemoryModuleType.WALK_TARGET);
        memories.forEach(memory -> types.add(memory.get()));
        brain = new Brain<>(types.build(), List.of(), ImmutableList.of(), () -> null);
        brain.setMemory(MemoryModuleTypes.VILLAGE.get(), villageId);
        when(villager.getBrain()).thenReturn(brain);
        when(villager.getUUID()).thenReturn(UUID.randomUUID());
        when(villager.getProfession()).thenReturn(profession);
        when(villager.getInventory()).thenReturn(mock(VillagerInventory.class));
        when(villager.level()).thenReturn(level);
        when(villager.blockPosition()).thenReturn(BlockPos.ZERO);
        when(level.getRandom()).thenReturn(RandomSource.create(0));
    }

    @Test
    void minerRequestsAPickaxeWithoutSpecifyingATier() {
        Miner miner = new Miner();
        miner.onDatapackReload(JsonParser.parseString("""
                {"tools":[{"items":["#minecraft:pickaxes"]}]}
                """).getAsJsonObject());
        when(villager.getProfession()).thenReturn(miner);
        new HasTool().doTick(level, villager);
        var request = brain.getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElseThrow();
        assertEquals("villagetale.wanted.pickaxe", request.getDescriptionId());
        assertEquals("#minecraft:pickaxes", request.getSearchKey());
    }

    @Test
    void filtersNameOneItemOrDescribeTheWorkplaceCategory() {
        IVillageZone workplace = mock(IVillageZone.class);
        try (var villages = mockStatic(VillagesHelper.class)) {
            villages.when(() -> VillagesHelper.getWorkplaceZone(level, villager)).thenReturn(workplace);
            when(workplace.getType()).thenReturn(new Farmland());
            when(workplace.getFilter()).thenReturn(List.of(new ItemStack(Items.CARROT)));
            assertEquals(Items.CARROT.getDescriptionId(), ItemMatcher.RESOURCES.getFor(villager).get(0).getDescriptionId());
            when(workplace.getFilter()).thenReturn(List.of(new ItemStack(Items.CARROT), new ItemStack(Items.POTATO)));
            assertEquals("villagetale.wanted.crops", ItemMatcher.RESOURCES.getFor(villager).get(0).getDescriptionId());
            when(workplace.getType()).thenReturn(new Forest());
            when(workplace.getFilter()).thenReturn(List.of(new ItemStack(Items.BIRCH_SAPLING), new ItemStack(Items.OAK_SAPLING)));
            assertEquals("villagetale.wanted.saplings", ItemMatcher.RESOURCES.getFor(villager).get(0).getDescriptionId());
        }
    }

    @Test
    void missingHoeReleasesTheSearchAndVillagerWalksForSeeds() {
        when(profession.getTools()).thenReturn(List.of(hoe));
        when(profession.getAlwaysWantedItems(villager)).thenReturn(List.of(hoe, seeds));
        var tools = new HasTool();
        tools.doTick(level, villager);
        assertEquals(hoe, brain.getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElseThrow());
        brain.setMemory(MemoryModuleTypes.ALREADY_SCANNED_STORAGES.get(), List.of(UUID.randomUUID()));
        StorageSearch.failed(brain, hoe, 0);
        tools.doTick(level, villager);
        assertFalse(brain.hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get()));
        assertFalse(brain.hasMemoryValue(MemoryModuleTypes.ALREADY_SCANNED_STORAGES.get()));

        IVillageCapability village = mock(IVillageCapability.class);
        IVillageZone zone = mock(IVillageZone.class);
        BlockPos storage = new BlockPos(20, 0, 0);
        when(zone.getType()).thenReturn(new Storage());
        when(zone.getUUID()).thenReturn(UUID.randomUUID());
        when(zone.getStartPosition()).thenReturn(storage);
        when(zone.getClaims(0)).thenReturn(Map.of(storage, Optional.empty()));
        when(village.getZones()).thenReturn(List.of(zone));
        IVillageZone workplace = mock(IVillageZone.class);
        try (var villages = mockStatic(VillagesHelper.class)) {
            villages.when(() -> VillagesHelper.getWorkplaceZone(level, villager)).thenReturn(workplace);
            villages.when(() -> VillagesHelper.getVillageCapability(level, villageId)).thenReturn(village);
            new HasResources().doTick(level, villager);
            assertEquals(seeds, brain.getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElseThrow());
            assertTrue(new GoToNearestStorage().tryStart(level, villager, 0));
            assertEquals(storage, brain.getMemory(MemoryModuleType.WALK_TARGET).orElseThrow().getTarget().currentBlockPosition());
        }
    }

    @Test
    void skipsMissingFirstToolWithoutBlockingTheNextTool() {
        var axe = new WantedItem(Items.IRON_AXE, 1, 0);
        when(profession.getTools()).thenReturn(List.of(hoe, axe));
        StorageSearch.failed(brain, hoe, 0);
        new HasTool().doTick(level, villager);
        assertEquals(axe, brain.getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElseThrow());
    }

    @Test
    void repeatedMissesDoNotDuplicateOrExtendTheCooldown() {
        StorageSearch.failed(brain, hoe, 100);
        StorageSearch.failed(brain, new WantedItem(Items.IRON_HOE, 2, 1), 200);
        assertEquals(1, brain.getMemory(MemoryModuleTypes.COULD_NOT_FIND_ITEM.get()).orElseThrow().size());
        StorageSearch.failed(brain, seeds, 300);
        assertFalse(StorageSearch.request(brain, hoe, 18099));
        assertTrue(StorageSearch.request(brain, hoe, 18100));
        assertTrue(StorageSearch.isOnCooldown(brain, seeds, 18100));
        StorageSearch.expire(brain, 18100);
        assertEquals(1, brain.getMemory(MemoryModuleTypes.COULD_NOT_FIND_ITEM.get()).orElseThrow().size());
        StorageSearch.expire(brain, 18300);
        assertFalse(brain.hasMemoryValue(MemoryModuleTypes.COULD_NOT_FIND_ITEM.get()));
    }

    @Test
    void findingBreadAlsoClearsMissingFoodButNotMissingTools() {
        var food = ItemMatcher.FOOD.getFor(villager).get(0);
        assertEquals("villagetale.wanted.food", food.getDescriptionId());
        var bread = new WantedItem(Items.BREAD, 1, 0);
        StorageSearch.failed(brain, food, 0);
        StorageSearch.failed(brain, hoe, 0);
        assertTrue(StorageSearch.request(brain, bread, 1));
        StorageSearch.found(brain, bread, new ItemStack(Items.BREAD));
        assertFalse(StorageSearch.isOnCooldown(brain, food, 1));
        assertTrue(StorageSearch.isOnCooldown(brain, hoe, 1));
        assertEquals(bread, brain.getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElseThrow());
        StorageSearch.found(brain, hoe, new ItemStack(Items.IRON_HOE));
        assertFalse(brain.hasMemoryValue(MemoryModuleTypes.COULD_NOT_FIND_ITEM.get()));
    }
}
