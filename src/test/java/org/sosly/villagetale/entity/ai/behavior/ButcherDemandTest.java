package org.sosly.villagetale.entity.ai.behavior;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ReloadableServerRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.AlternativesEntry;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.sosly.villagetale.data.CullingTarget;
import org.sosly.villagetale.data.LivingEntityFoodData;
import org.sosly.villagetale.data.Production.Demand;
import org.sosly.villagetale.data.VillagerStats;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.ai.ButcherProducts;
import org.sosly.villagetale.entity.ai.CraftingTest;
import org.sosly.villagetale.entity.ai.GatheringOrder;
import org.sosly.villagetale.entity.ai.ToolReplacements;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.type.Butchery;
import org.sosly.villagetale.zone.type.Pen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.sosly.villagetale.entity.ai.GatheringOrder.item;

class ButcherDemandTest extends CraftingTest {
    private final ResourceLocation beef = item(Items.BEEF);
    private final ResourceLocation mutton = item(Items.MUTTON);
    private final Animal animal = mock(Animal.class);
    private final Zone pen = new Zone(null, UUID.randomUUID(), null, 1, new Box(new AABB(0, 0, 0, 10, 4, 2)), new Pen());
    private final Zone shop = new Zone(null, UUID.randomUUID(), null, 2, new Box(new AABB(12, 0, 0, 16, 4, 4)), new Butchery());
    private final ItemStack lead = new ItemStack(Items.LEAD);
    private final ItemStack axe = new ItemStack(Items.IRON_AXE);
    private MockedStatic<VillagesHelper> villages;

    @BeforeEach
    void setUp() {
        villages = mockStatic(VillagesHelper.class);
        villages.when(() -> VillagesHelper.getVillageCapability(level, villageId)).thenReturn(village);
        villages.when(() -> VillagesHelper.getWorkplaceZone(level, villager)).thenReturn(shop);
        villages.when(() -> VillagesHelper.getZoneById(level, villageId, pen.getUUID())).thenReturn(pen);
        pen.setEntityTypeFilter(Set.of(EntityType.getKey(EntityType.COW)));
        shop.setEntityTypeFilter(pen.getEntityTypeFilter());
        when(villager.getVillage()).thenReturn(Optional.of(villageId));
        when(villager.getStats()).thenReturn(new VillagerStats());
        when(villager.getFoodData()).thenReturn(mock(LivingEntityFoodData.class));
        when(villager.getLookControl()).thenReturn(mock(LookControl.class));
        when(villager.getMainHandItem()).thenReturn(lead);
        when(villager.equipWorkItem(any())).thenReturn(true);
        when(inventory.getContainerSize()).thenReturn(2);
        when(inventory.getItem(0)).thenReturn(lead);
        when(inventory.getItem(1)).thenReturn(axe);
        when(animal.getUUID()).thenReturn(UUID.randomUUID());
        when(animal.isAlive()).thenReturn(true);
        when(animal.blockPosition()).thenReturn(BlockPos.ZERO);
        doReturn(EntityType.COW).when(animal).getType();
        brain.setMemory(MemoryModuleTypes.FOUND_ENTITY.get(), new CullingTarget(pen.getUUID(), animal));
        installLoot();
    }

    private void installLoot() {
        MinecraftServer server = mock(MinecraftServer.class);
        ReloadableServerRegistries.Holder loot = mock(ReloadableServerRegistries.Holder.class);
        when(level.getServer()).thenReturn(server);
        when(level.registryAccess()).thenReturn(RegistryAccess.EMPTY);
        when(server.reloadableRegistries()).thenReturn(loot);
        ResourceKey<LootTable> root = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("test", "root"));
        ResourceKey<LootTable> child = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("test", "child"));
        when(animal.getLootTable()).thenReturn(root);
        when(loot.getLootTable(root)).thenReturn(LootTable.lootTable().withPool(LootPool.lootPool()
                .add(LootItem.lootTableItem(Items.BEEF)).add(LootItem.lootTableItem(Items.FEATHER))
                .add(NestedLootTable.lootTableReference(child))).build());
        when(loot.getLootTable(child)).thenReturn(LootTable.lootTable().withPool(LootPool.lootPool()
                .add(AlternativesEntry.alternatives(LootItem.lootTableItem(Items.MUTTON), LootItem.lootTableItem(Items.BEEF)))
                .add(NestedLootTable.lootTableReference(root))).build());
    }

    @AfterEach
    void tearDown() {
        villages.close();
    }

    @Test
    void inspectsReferencedAlternativesOnceWithoutSamplingOrCountingIncidentalDrops() {
        production.add(Map.of(beef, 0, mutton, 1, item(Items.FEATHER), 1));
        assertEquals(Map.of(mutton, 1), new ButcherProducts(level, production).needed(animal));
        verify(level, never()).getRandom();
        verify(animal, never()).getRandom();
    }

    @Test
    void belowLimitDeliveryKeepsBothClaimsThroughSlaughterAfterDemandDisappears() throws ReflectiveOperationException {
        var goals = Mob.class.getDeclaredField("goalSelector");
        goals.setAccessible(true);
        goals.set(animal, mock(GoalSelector.class));
        herd(3);
        production.add(Map.of(beef, 1, mutton, 2));
        BringAnimalToButchery transport = startTransport();
        assertEquals(Demand.SATISFIED, production.demand(beef, 0));
        assertEquals(Demand.NEEDED, production.demand(mutton, 0));
        assertTrue(production.hasClaim(mutton, villagerId, 0));
        production.edit(beef, 0);
        production.remove(mutton);
        for (int i = 0; i <= 10; i++) {
            transport.tick(level, villager, i);
        }
        verify(animal).setLeashedTo(villager, true);
        when(animal.getLeashHolder()).thenReturn(villager);
        when(animal.blockPosition()).thenReturn(shop.getStartPosition());
        when(villager.blockPosition()).thenReturn(shop.getStartPosition());
        for (int i = 11; i <= 21; i++) {
            transport.tick(level, villager, i);
        }
        when(animal.getLeashHolder()).thenReturn(null);
        assertFalse(transport.canStillUse(level, villager, 22));
        transport.onStop(level, villager, 22);
        assertEquals(villagerId, shop.getActiveEntityClaims(22).get(animal.getUUID()));
        assertTrue(production.hasClaim(beef, villagerId, 22));
        SlaughterAnimal slaughter = new SlaughterAnimal();
        assertTrue(slaughter.checkExtraStartConditions(level, villager));
        slaughter.onStart(level, villager, 23);
        GatheringOrder.checkDelivery(villager, 23);
        assertTrue(production.hasClaim(beef, villagerId, 23));
        when(villager.getMainHandItem()).thenReturn(axe);
        when(villager.getRandom()).thenReturn(mock(RandomSource.class));
        when(level.damageSources()).thenReturn(mock(DamageSources.class));
        assertTrue(slaughter.canStillUse(level, villager, 24));
        try (var tools = mockStatic(ToolReplacements.class)) {
            slaughter.workTicks = slaughter.duration - 1;
            slaughter.tick(level, villager, 24);
        }
        verify(animal).hurt(null, Float.MAX_VALUE);
        assertFalse(production.hasClaim(beef, villagerId, 24));
        assertFalse(production.hasClaim(mutton, villagerId, 24));
        slaughter.onStop(level, villager, 25);
        assertTrue(shop.getActiveEntityClaims(25).isEmpty());
    }

    @Test
    void rechecksProtectedPairBeforeLeashingAndReleasesAbandonedWork() {
        production.add(Map.of(beef, 1));
        herd(3);
        BringAnimalToButchery transport = startTransport();
        herd(2);
        for (int i = 0; i <= 10; i++) {
            transport.tick(level, villager, i);
        }
        verify(animal, never()).setLeashedTo(villager, true);
        assertFalse(transport.canStillUse(level, villager, 11));
        transport.onStop(level, villager, 11);
        assertTrue(shop.getActiveEntityClaims(11).isEmpty());
        assertEquals(Demand.NEEDED, production.demand(beef, 11));
    }

    private BringAnimalToButchery startTransport() {
        BringAnimalToButchery transport = new BringAnimalToButchery();
        assertTrue(transport.checkExtraStartConditions(level, villager));
        transport.onStart(level, villager, 0);
        assertTrue(transport.canStillUse(level, villager, 0));
        return transport;
    }

    private void herd(int count) {
        Animal cow = mock(Animal.class);
        doReturn(EntityType.COW).when(cow).getType();
        when(level.getEntitiesOfClass(eq(Animal.class), eq(pen.getShape().getBounds()), any()))
                .thenReturn(List.of(animal, cow, cow).subList(0, count));
    }
}
