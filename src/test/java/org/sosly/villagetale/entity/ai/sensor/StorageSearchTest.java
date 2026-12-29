package org.sosly.villagetale.entity.ai.sensor;

import com.google.common.collect.ImmutableList;
import com.google.gson.JsonParser;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.RegistryObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.sosly.villagetale.api.IProfession;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.ZoneSetting;
import org.sosly.villagetale.capability.village.VillageCapability;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.LivingEntityFoodData;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.data.TagKeys;
import org.sosly.villagetale.data.VillagerActivity;
import org.sosly.villagetale.data.WantedItem;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.VillagerInventory;
import org.sosly.villagetale.entity.ai.StorageSearch;
import org.sosly.villagetale.entity.ai.ToolReplacements;
import org.sosly.villagetale.entity.ai.behavior.FulfillRequisition;
import org.sosly.villagetale.entity.ai.behavior.GetFromContainer;
import org.sosly.villagetale.entity.ai.behavior.GoToNearestStorage;
import org.sosly.villagetale.entity.ai.behavior.PutInContainer;
import org.sosly.villagetale.entity.ai.behavior.VillagerBehavior;
import org.sosly.villagetale.event.VillagerActivityEvent;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.helper.ItemMatcher;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.profession.ProfessionRegistry;
import org.sosly.villagetale.profession.professions.Miner;
import org.sosly.villagetale.profession.professions.Porter;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.shape.Point;
import org.sosly.villagetale.zone.type.Farmland;
import org.sosly.villagetale.zone.type.Forest;
import org.sosly.villagetale.zone.type.Storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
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
    private final VillageCapability village = new VillageCapability();
    private final Set<BlockPos> containers = new HashSet<>();
    private final double interactionDistance = CommonConfig.interactionDistance;
    private final BlockPos local = new BlockPos(3, 0, 0);
    private final BlockPos shared = new BlockPos(1, 0, 0);
    private final SimpleContainer carried = new SimpleContainer(1);
    private Brain<Villager> brain;

    @BeforeAll
    static void bootstrap() throws ReflectiveOperationException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        memories = List.of(MemoryModuleTypes.VILLAGE, MemoryModuleTypes.WANTED_ITEM, MemoryModuleTypes.FOUND_ITEM,
                MemoryModuleTypes.ALREADY_SCANNED_STORAGES, MemoryModuleTypes.COULD_NOT_FIND_ITEM,
                MemoryModuleTypes.BREAK_END, MemoryModuleTypes.ITEMS_TO_DEPOSIT, MemoryModuleTypes.DEPOSIT_ATTEMPTS,
                MemoryModuleTypes.BUSY, MemoryModuleTypes.CURRENT_RECIPE, MemoryModuleTypes.FOLLOWING_PLAYER);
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
        CommonConfig.interactionDistance = 4.5;
        when(villager.getFoodData()).thenReturn(mock(LivingEntityFoodData.class));
        when(villager.getLookControl()).thenReturn(mock(LookControl.class));
        ServerChunkCache source = mock(ServerChunkCache.class);
        LevelChunk chunk = mock(LevelChunk.class);
        when(level.getChunkSource()).thenReturn(source);
        when(source.getChunkNow(0, 0)).thenReturn(chunk);
        when(chunk.getBlockEntitiesPos()).thenReturn(containers);
        VillagerInventory inventory = villager.getInventory();
        when(inventory.getContainerSize()).thenReturn(1);
        when(inventory.getItem(0)).thenAnswer(call -> carried.getItem(0));
        when(inventory.canAddItem(any())).thenAnswer(call -> carried.canAddItem(call.getArgument(0)));
        when(inventory.addItem(any())).thenAnswer(call -> carried.addItem(call.getArgument(0)));
    }

    @AfterEach
    void restoreDistance() {
        CommonConfig.interactionDistance = interactionDistance;
    }

    private MockedStatic<VillagesHelper> resolveVillage() {
        var villages = mockStatic(VillagesHelper.class);
        villages.when(() -> VillagesHelper.getVillageCapability(level, villageId)).thenReturn(village);
        return villages;
    }

    private Zone workplace() {
        Zone zone = new Zone(null, UUID.randomUUID(), village, 1, new Point(local), new Farmland());
        village.addZone(zone);
        village.putResident(new Resident(villager.getUUID(), "Farmer", profession.getID(), null, zone.getUUID()));
        return zone;
    }

    private BarrelBlockEntity container(BlockPos pos, int count) {
        containers.add(pos);
        BlockState state = mock(BlockState.class);
        when(state.is(TagKeys.STORAGE_CONTAINERS)).thenReturn(true);
        when(state.getBlock()).thenReturn(Blocks.BARREL);
        when(level.hasChunkAt(pos)).thenReturn(true);
        when(level.getBlockState(pos)).thenReturn(state);
        var container = new BarrelBlockEntity(pos, Blocks.BARREL.defaultBlockState());
        when(level.getBlockEntity(pos)).thenReturn(container);
        container.setItem(0, new ItemStack(Items.WHEAT_SEEDS, count));
        return container;
    }

    private BarrelBlockEntity communal(BlockPos pos, int count) {
        village.addZone(new Zone(null, UUID.randomUUID(), village, 1, new Point(pos), new Storage()));
        return container(pos, count);
    }

    private void interact(VillagerBehavior behavior, long start) {
        assertTrue(behavior.tryStart(level, villager, start));
        try (var ignored = mockConstruction(FakePlayer.class, (player, context) -> when(player.isSpectator()).thenReturn(true))) {
            behavior.tickOrStop(level, villager, start);
        }
        behavior.tickOrStop(level, villager, start + 40);
        behavior.tickOrStop(level, villager, start + 41);
    }

    @Test
    void partialSearchUsesAllLocalSlotsThenTakesOnlyTheRemainderFromCloserCommunalStorage() {
        workplace();
        var first = container(local, 3);
        first.setItem(1, new ItemStack(Items.WHEAT_SEEDS, 2));
        var second = communal(shared, 20);
        var sensor = new IsItemInStorage();
        try (var ignored = resolveVillage()) {
            StorageSearch.request(brain, seeds, 0);
            sensor.doTick(level, villager);
            interact(new GetFromContainer(), 0);
            assertEquals(5, carried.countItem(Items.WHEAT_SEEDS));
            assertEquals(0, first.countItem(Items.WHEAT_SEEDS));
            assertEquals(20, second.countItem(Items.WHEAT_SEEDS));
            sensor.doTick(level, villager);
            interact(new GetFromContainer(), 50);
            assertEquals(16, carried.countItem(Items.WHEAT_SEEDS));
            assertEquals(9, second.countItem(Items.WHEAT_SEEDS));
            assertFalse(brain.hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get()));
        }
    }

    @Test
    void exhaustsMultipleWorkplaceContainersBeforeCommunalStorage() {
        workplace().setShape(new Box(new AABB(3, 0, 0, 5, 1, 1)));
        var first = container(local, 2);
        var next = container(local.east(), 8);
        var last = communal(shared, 30);
        var sensor = new IsItemInStorage();
        try (var ignored = resolveVillage()) {
            StorageSearch.request(brain, seeds, 0);
            var get = new GetFromContainer();
            sensor.doTick(level, villager);
            interact(get, 0);
            sensor.doTick(level, villager);
            interact(get, 50);
            assertTrue(first.isEmpty());
            assertTrue(next.isEmpty());
            assertEquals(30, last.countItem(Items.WHEAT_SEEDS));
            sensor.doTick(level, villager);
            interact(get, 100);
            assertEquals(16, carried.countItem(Items.WHEAT_SEEDS));
            assertEquals(24, last.countItem(Items.WHEAT_SEEDS));
        }
    }

    @Test
    void defaultDepositsBypassTheWorkplace() {
        workplace();
        var first = container(local, 0);
        var second = communal(shared, 0);
        carried.setItem(0, new ItemStack(Items.WHEAT_SEEDS, 8));
        try (var ignored = resolveVillage()) {
            brain.setMemory(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get(), Map.of(BuiltInRegistries.ITEM.getKey(Items.WHEAT_SEEDS), 8));
            interact(new PutInContainer(), 0);
            assertTrue(first.isEmpty());
            assertEquals(8, second.countItem(Items.WHEAT_SEEDS));
            assertTrue(village.getRequisitions().serializeNBT().isEmpty());
        }
    }

    @Test
    void localOnlyStorageSupportsRetrievalAndOptInDeposit() {
        Zone zone = workplace();
        var first = container(local, 16);
        try (var ignored = resolveVillage()) {
            StorageSearch.request(brain, seeds, 0);
            new IsItemInStorage().doTick(level, villager);
            interact(new GetFromContainer(), 0);
            assertEquals(16, carried.countItem(Items.WHEAT_SEEDS));
            brain.setMemory(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get(), Map.of(BuiltInRegistries.ITEM.getKey(Items.WHEAT_SEEDS), 6));
            assertFalse(new PutInContainer().tryStart(level, villager, 45));
            zone.setConfiguration(ZoneSetting.DEPOSIT_LOCALLY.id(), 1);
            interact(new PutInContainer(), 50);
            assertEquals(10, carried.countItem(Items.WHEAT_SEEDS));
            assertEquals(6, first.countItem(Items.WHEAT_SEEDS));
        }
    }

    @Test
    void depositsFillLocalSpaceBeforeSendingOnlyOverflowToCommunalStorage() {
        workplace().setConfiguration(ZoneSetting.DEPOSIT_LOCALLY.id(), 1);
        var first = container(local, 62);
        for (int slot = 1; slot < first.getContainerSize(); slot++) {
            first.setItem(slot, new ItemStack(Items.COAL, 64));
        }
        var second = communal(shared, 0);
        carried.setItem(0, new ItemStack(Items.WHEAT_SEEDS, 8));
        try (var ignored = resolveVillage()) {
            brain.setMemory(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get(), Map.of(BuiltInRegistries.ITEM.getKey(Items.WHEAT_SEEDS), 8));
            var put = new PutInContainer();
            interact(put, 0);
            assertEquals(64, first.countItem(Items.WHEAT_SEEDS));
            assertEquals(6, carried.countItem(Items.WHEAT_SEEDS));
            interact(put, 50);
            assertEquals(6, second.countItem(Items.WHEAT_SEEDS));
            var pickup = village.getRequisitions().claim(UUID.randomUUID());
            assertEquals(2, pickup.remaining());
            assertTrue(pickup.requested().is(Items.WHEAT_SEEDS));
            assertEquals(1, village.getRequisitions().serializeNBT().size());
            assertTrue(carried.isEmpty());
            assertFalse(brain.hasMemoryValue(MemoryModuleTypes.ITEMS_TO_DEPOSIT.get()));
        }
    }

    @Test
    void cooldownWaitsForBothTiersAndOverlappingStorageIsNotSearchedTwice() {
        workplace();
        var overlap = communal(local, 0);
        communal(shared, 0);
        var sensor = new IsItemInStorage();
        try (var ignored = resolveVillage()) {
            StorageSearch.request(brain, seeds, 0);
            sensor.doTick(level, villager);
            assertFalse(StorageSearch.isOnCooldown(brain, seeds, 0));
            overlap.setItem(0, new ItemStack(Items.WHEAT_SEEDS, 16));
            sensor.doTick(level, villager);
            sensor.doTick(level, villager);
            assertFalse(brain.hasMemoryValue(MemoryModuleTypes.FOUND_ITEM.get()));
            assertTrue(StorageSearch.isOnCooldown(brain, seeds, 0));
        }
    }

    @Test
    void fullInventoryDoesNotTurnAvailableSuppliesIntoAMissingItemCooldown() {
        workplace();
        var first = container(local, 12);
        carried.setItem(0, new ItemStack(Items.WHEAT_SEEDS, 63));
        var bulk = new WantedItem(Items.WHEAT_SEEDS, 80, 0);
        var sensor = new IsItemInStorage();
        try (var ignored = resolveVillage()) {
            StorageSearch.request(brain, bulk, 0);
            sensor.doTick(level, villager);
            interact(new GetFromContainer(), 0);
            sensor.doTick(level, villager);
            assertEquals(64, carried.countItem(Items.WHEAT_SEEDS));
            assertEquals(11, first.countItem(Items.WHEAT_SEEDS));
            assertFalse(brain.hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get()));
            assertFalse(StorageSearch.isOnCooldown(brain, bulk, 50));
        }
    }

    @Test
    void losingTheAssignmentWhileSearchingPreventsExtraction() {
        workplace();
        var first = container(local, 16);
        var second = communal(shared, 16);
        var sensor = new IsItemInStorage();
        try (var ignored = resolveVillage()) {
            StorageSearch.request(brain, seeds, 0);
            sensor.doTick(level, villager);
            var get = new GetFromContainer();
            assertTrue(get.tryStart(level, villager, 0));
            try (var players = mockConstruction(FakePlayer.class, (player, context) -> when(player.isSpectator()).thenReturn(true))) {
                get.tickOrStop(level, villager, 0);
            }
            village.putResident(village.getResidents().get(villager.getUUID()).withWorkplace(null));
            get.tickOrStop(level, villager, 40);
            get.tickOrStop(level, villager, 41);
            assertTrue(carried.isEmpty());
            sensor.doTick(level, villager);
            interact(get, 50);
            assertEquals(16, first.countItem(Items.WHEAT_SEEDS));
            assertTrue(second.isEmpty());
        }
    }

    @Test
    void unreachableLocalContainerDoesNotBlockCommunalPickup() {
        var distant = new BlockPos(14, 0, 0);
        workplace().setShape(new Point(distant));
        container(distant, 16);
        communal(shared, 16);
        var sensor = new IsItemInStorage();
        try (var ignored = resolveVillage()) {
            StorageSearch.request(brain, seeds, 0);
            sensor.doTick(level, villager);
            var walk = new GoToNearestStorage();
            assertTrue(walk.tryStart(level, villager, 0));
            assertEquals(distant, brain.getMemory(MemoryModuleType.WALK_TARGET).orElseThrow().getTarget().currentBlockPosition());
            walk.tickOrStop(level, villager, 201);
            sensor.doTick(level, villager);
            assertEquals(shared, brain.getMemory(MemoryModuleTypes.FOUND_ITEM.get()).orElseThrow().containerPos());
            interact(new GetFromContainer(), 210);
            assertEquals(16, carried.countItem(Items.WHEAT_SEEDS));
        }
    }

    @Test
    void failedClaimFallsBackWithoutTakingFromTheReservedContainer() {
        workplace();
        var first = container(local, 16);
        communal(shared, 16);
        village.getStorage().claim(local, UUID.randomUUID(), 0);
        var sensor = new IsItemInStorage();
        try (var ignored = resolveVillage()) {
            StorageSearch.request(brain, seeds, 0);
            sensor.doTick(level, villager);
            var get = new GetFromContainer();
            assertTrue(get.tryStart(level, villager, 0));
            get.tickOrStop(level, villager, 0);
            get.tickOrStop(level, villager, 1);
            sensor.doTick(level, villager);
            interact(get, 2);
            assertEquals(16, first.countItem(Items.WHEAT_SEEDS));
            assertEquals(16, carried.countItem(Items.WHEAT_SEEDS));
        }
    }

    private Zone porterWorkplace() {
        Zone zone = new Zone(null, UUID.randomUUID(), village, 1, new Point(local), new Farmland());
        village.addZone(zone);
        village.putResident(new Resident(villager.getUUID(), "Porter", Porter.ID, null, null));
        when(villager.getProfession()).thenReturn(new Porter());
        brain.addActivity(Activity.WORK, ImmutableList.of());
        brain.addActivity(Activity.REST, ImmutableList.of());
        brain.setActiveActivityIfPossible(Activity.WORK);
        return zone;
    }

    @Test
    void porterCollectsOnlyAvailableGoodsAndKeepsThemAcrossRestUntilDelivery() {
        var zone = porterWorkplace();
        var source = container(local, 24);
        var destination = communal(shared, 0);
        var orders = village.getRequisitions();
        orders.pickup(zone.getUUID(), new ItemStack(Items.WHEAT_SEEDS, 64));
        var trip = new FulfillRequisition();
        try (var ignored = resolveVillage()) {
            interact(trip, 0);
            assertTrue(source.isEmpty());
            assertEquals(24, carried.countItem(Items.WHEAT_SEEDS));
            assertTrue(InventoryHelper.itemsToDeposit(villager).isEmpty());
            brain.setActiveActivityIfPossible(Activity.REST);
            assertFalse(trip.tryStart(level, villager, 45));
            assertEquals(24, orders.active(villager.getUUID()).cargo().getCount());
            brain.setActiveActivityIfPossible(Activity.WORK);
            interact(trip, 50);
            assertTrue(carried.isEmpty());
            assertEquals(24, destination.countItem(Items.WHEAT_SEEDS));
            assertTrue(orders.serializeNBT().isEmpty());
        }
    }

    @Test
    void onePickupCanSpanMultipleContainersOnBothLegs() {
        var zone = porterWorkplace();
        zone.setShape(new Box(new AABB(3, 0, 0, 5, 1, 1)));
        var first = container(local, 10);
        var second = container(local.east(), 18);
        var near = communal(shared, 61);
        for (int slot = 1; slot < near.getContainerSize(); slot++) {
            near.setItem(slot, new ItemStack(Items.COAL, 64));
        }
        var far = communal(shared.east(), 0);
        var orders = village.getRequisitions();
        orders.pickup(zone.getUUID(), new ItemStack(Items.WHEAT_SEEDS, 25));
        try (var ignored = resolveVillage()) {
            var trip = new FulfillRequisition();
            interact(trip, 0);
            interact(trip, 50);
            assertTrue(first.isEmpty());
            assertEquals(3, second.countItem(Items.WHEAT_SEEDS));
            assertEquals(25, carried.countItem(Items.WHEAT_SEEDS));
            interact(trip, 100);
            assertEquals(64, near.countItem(Items.WHEAT_SEEDS));
            assertEquals(22, orders.active(villager.getUUID()).cargo().getCount());
            interact(trip, 150);
            assertEquals(22, far.countItem(Items.WHEAT_SEEDS));
            assertTrue(carried.isEmpty());
            assertTrue(orders.serializeNBT().isEmpty());
        }
    }

    @Test
    void porterDeliversWornMatchingToolWithoutGeneratingAPickup() {
        var zone = porterWorkplace();
        var destination = container(local, 0);
        var source = communal(shared, 0);
        ItemStack replacement = new ItemStack(Items.STONE_HOE);
        replacement.setDamageValue(replacement.getMaxDamage() - 1);
        source.setItem(0, replacement.copy());
        var tool = new WantedItem("hoes", stack -> stack.is(Items.STONE_HOE) || stack.is(Items.IRON_HOE), 1, 0);
        when(profession.getTools()).thenReturn(List.of(tool));
        when(profession.getID()).thenReturn(new ResourceLocation("test", "delivery_worker"));
        UUID worker = UUID.randomUUID();
        village.putResident(new Resident(worker, "Farmer", profession.getID(), null, zone.getUUID()));
        var orders = village.getRequisitions();
        orders.requestTool(zone.getUUID(), worker, tool, new ItemStack(Items.IRON_HOE));
        ProfessionRegistry.INSTANCE.register(profession);
        try (var ignored = resolveVillage()) {
            var trip = new FulfillRequisition();
            interact(trip, 0);
            assertTrue(source.isEmpty());
            assertTrue(ItemStack.matches(replacement, carried.getItem(0)));
            interact(trip, 50);
            assertTrue(carried.isEmpty());
            assertTrue(ItemStack.matches(replacement, destination.getItem(0)));
            assertTrue(orders.serializeNBT().isEmpty());
        } finally {
            ProfessionRegistry.INSTANCE.getProfessions().remove(profession);
        }
    }

    @Test
    void failedDeliveryReleasesActualCargoForSurplusDeposit() {
        var zone = porterWorkplace();
        var source = container(local, 32);
        var orders = village.getRequisitions();
        orders.pickup(zone.getUUID(), new ItemStack(Items.WHEAT_SEEDS, 32));
        var trip = new FulfillRequisition();
        try (var ignored = resolveVillage()) {
            interact(trip, 0);
            assertTrue(source.isEmpty());
            assertTrue(InventoryHelper.itemsToDeposit(villager).isEmpty());
            assertFalse(trip.tryStart(level, villager, 50));
            assertTrue(orders.serializeNBT().isEmpty());
            assertEquals(32, carried.countItem(Items.WHEAT_SEEDS));
            assertEquals(32, InventoryHelper.itemsToDeposit(villager).get(BuiltInRegistries.ITEM.getKey(Items.WHEAT_SEEDS)));
        }
    }

    @Test
    void replacementsRequireLocalStorageAndRespectTheInclusiveThreshold() {
        workplace();
        when(villager.getVillage()).thenReturn(Optional.of(villageId));
        when(profession.getTools()).thenReturn(List.of(hoe));
        var current = new ItemStack(Items.IRON_HOE);
        carried.setItem(0, current);
        var orders = village.getRequisitions();
        var tools = new HasTool();
        try (var ignored = resolveVillage()) {
            current.setDamageValue(200);
            tools.doTick(level, villager);
            assertTrue(orders.serializeNBT().isEmpty());
            var barrel = container(local, 0);
            current.setDamageValue(199);
            tools.doTick(level, villager);
            assertTrue(orders.serializeNBT().isEmpty());
            current.setDamageValue(200);
            var spare = new ItemStack(Items.IRON_HOE);
            spare.setDamageValue(249);
            barrel.setItem(0, spare);
            tools.doTick(level, villager);
            assertTrue(orders.serializeNBT().isEmpty());
            barrel.clearContent();
            ToolReplacements.afterUse(level, villager, current);
            tools.doTick(level, villager);
            assertEquals(1, orders.serializeNBT().size());
            assertFalse(brain.hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get()));
            assertEquals(200, current.getDamageValue());
            current.shrink(1);
            ToolReplacements.afterUse(level, villager, current);
            assertTrue(orders.serializeNBT().isEmpty());
            assertEquals(hoe, brain.getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElseThrow());
        }
    }

    @Test
    void workerWaitsOnlyWhileTheBrokenToolsDeliveryIsClaimed() {
        var zone = workplace();
        when(villager.getVillage()).thenReturn(Optional.of(villageId));
        when(profession.getTools()).thenReturn(List.of(hoe));
        var orders = village.getRequisitions();
        orders.requestTool(zone.getUUID(), villager.getUUID(), hoe, new ItemStack(Items.IRON_HOE));
        var order = orders.claim(UUID.randomUUID());
        try (var ignored = resolveVillage(); var events = mockStatic(VillagerActivityEvent.class)) {
            ToolReplacements.afterUse(level, villager, ItemStack.EMPTY);
            var tools = new HasTool();
            tools.doTick(level, villager);
            assertFalse(brain.hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get()));
            events.verify(() -> VillagerActivityEvent.publish(villager, VillagerActivity.Type.OBSERVATION, "requisition", 0,
                    Map.of(VillagerActivity.RESULT, "waiting", VillagerActivity.TARGET_NAME, Items.IRON_HOE.getDescriptionId())));
            orders.fail(order, villager, "missing");
            events.verify(() -> VillagerActivityEvent.publish(villager, VillagerActivity.Type.OBSERVATION, "requisition", 0,
                    Map.of(VillagerActivity.RESULT, "missing", VillagerActivity.TARGET_NAME, Items.IRON_HOE.getDescriptionId())));
            tools.doTick(level, villager);
            assertEquals(hoe, brain.getMemory(MemoryModuleTypes.WANTED_ITEM.get()).orElseThrow());
        }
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
        brain.setMemory(MemoryModuleTypes.ALREADY_SCANNED_STORAGES.get(), Set.of(BlockPos.ZERO));
        StorageSearch.failed(brain, hoe, 0);
        tools.doTick(level, villager);
        assertFalse(brain.hasMemoryValue(MemoryModuleTypes.WANTED_ITEM.get()));
        assertFalse(brain.hasMemoryValue(MemoryModuleTypes.ALREADY_SCANNED_STORAGES.get()));

        BlockPos storage = new BlockPos(12, 0, 0);
        communal(storage, 16);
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
