package org.sosly.villagetale.entity.ai;

import com.google.common.collect.ImmutableList;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraftforge.registries.RegistryObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.capability.village.VillageCapability;
import org.sosly.villagetale.data.Production;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.VillagerInventory;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public abstract class CraftingTest {
    private static final List<RegistryObject<? extends MemoryModuleType<?>>> TEMPORARY_MEMORIES = new ArrayList<>();
    private static List<RegistryObject<? extends MemoryModuleType<?>>> memories;
    protected final ServerLevel level = mock(ServerLevel.class);
    protected final Villager villager = mock(Villager.class);
    protected final VillagerInventory inventory = mock(VillagerInventory.class);
    protected final IVillageZone workplace = mock(IVillageZone.class);
    protected final UUID villagerId = UUID.randomUUID();
    protected final UUID villageId = UUID.randomUUID();
    protected final VillageCapability village = new VillageCapability();
    protected final Production production = village.getProduction();
    protected Brain<Villager> brain;

    @BeforeAll
    static void bootstrap() throws ReflectiveOperationException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        memories = List.of(MemoryModuleTypes.VILLAGE, MemoryModuleTypes.CURRENT_RECIPE,
                MemoryModuleTypes.ITEMS_TO_DEPOSIT, MemoryModuleTypes.DEPOSIT_ATTEMPTS, MemoryModuleTypes.WANTED_ITEM,
                MemoryModuleTypes.FOUND_ITEM, MemoryModuleTypes.ALREADY_SCANNED_STORAGES,
                MemoryModuleTypes.COULD_NOT_FIND_ITEM, MemoryModuleTypes.BUSY, MemoryModuleTypes.WORK_ZONE,
                MemoryModuleTypes.NEAREST_WORKSTATION, MemoryModuleTypes.GATHERING_ORDER, MemoryModuleTypes.SLAUGHTERABLE_ENTITY,
                MemoryModuleTypes.FOUND_ENTITY, MemoryModuleTypes.ALREADY_SCANNED_PENS, MemoryModuleTypes.GATES_TO_CLOSE);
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
    void createBrain() {
        var types = ImmutableList.<MemoryModuleType<?>>builder().add(MemoryModuleType.WALK_TARGET);
        memories.forEach(memory -> types.add(memory.get()));
        brain = new Brain<>(types.build(), List.of(), ImmutableList.of(), () -> null);
        brain.setMemory(MemoryModuleTypes.VILLAGE.get(), villageId);
        brain.setMemory(MemoryModuleTypes.WORK_ZONE.get(), UUID.randomUUID());
        brain.addActivity(Activity.WORK, ImmutableList.of());
        brain.addActivity(Activity.REST, ImmutableList.of());
        brain.setActiveActivityIfPossible(Activity.WORK);
        when(villager.getBrain()).thenReturn(brain);
        when(villager.getUUID()).thenReturn(villagerId);
        when(villager.level()).thenReturn(level);
        when(villager.getInventory()).thenReturn(inventory);
    }
}
