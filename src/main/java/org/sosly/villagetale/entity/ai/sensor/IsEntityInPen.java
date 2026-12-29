package org.sosly.villagetale.entity.ai.sensor;

import com.google.common.collect.ImmutableSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Items;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.CullingTarget;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.ButcherProducts;
import org.sosly.villagetale.entity.ai.StorageRoute;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.zone.PenPopulation;
import org.sosly.villagetale.zone.type.Pen;

public class IsEntityInPen extends VillagerSensor {
    public IsEntityInPen() {
        super("is_entity_in_pen", 20);
    }

    @Override
    protected void doTick(ServerLevel level, Villager villager) {
        var brain = villager.getBrain();
        if (brain.hasMemoryValue(MemoryModuleTypes.FOUND_ENTITY.get()) || brain.hasMemoryValue(MemoryModuleTypes.GATHERING_ORDER.get())
                || InventoryHelper.getItem(villager, stack -> stack.is(Items.LEAD)).isEmpty()) {
            return;
        }
        var village = StorageRoute.village(level, villager);
        if (village == null) {
            return;
        }
        IVillageZone pen = village.getZones().stream()
                .filter(zone -> Pen.ID.equals(zone.getType().getID()))
                .filter(zone -> villager.blockPosition().closerThan(zone.getStartPosition().atY(villager.blockPosition().getY()), CommonConfig.interactionDistance))
                .findFirst().orElse(null);
        List<UUID> scanned = brain.getMemory(MemoryModuleTypes.ALREADY_SCANNED_PENS.get()).orElse(List.of());
        if (pen == null || scanned.contains(pen.getUUID())) {
            return;
        }
        IVillageZone butchery = VillagesHelper.getWorkplaceZone(level, villager);
        if (butchery == null) {
            return;
        }
        Animal animal = select(level, villager, pen, butchery, new ButcherProducts(level, village.getProduction()));
        if (animal != null) {
            brain.setMemoryWithExpiry(MemoryModuleTypes.FOUND_ENTITY.get(), new CullingTarget(pen.getUUID(), animal), 2400L);
            brain.eraseMemory(MemoryModuleTypes.ALREADY_SCANNED_PENS.get());
            observe(level, villager, "found");
            return;
        }
        List<UUID> updatedList = new ArrayList<>(scanned);
        updatedList.add(pen.getUUID());
        brain.setMemoryWithExpiry(MemoryModuleTypes.ALREADY_SCANNED_PENS.get(), updatedList, 1000L);
        observe(level, villager, "missing");
    }

    static Animal select(ServerLevel level, Villager villager, IVillageZone pen, IVillageZone butchery, ButcherProducts products) {
        PenPopulation population = new PenPopulation(level, pen);
        var filter = butchery.getEntityTypeFilter();
        var claimed = butchery.getActiveEntityClaims(level.getGameTime());
        var tending = pen.getActiveEntityClaims(level.getGameTime());
        Animal fallback = null;
        for (Animal animal : population.animals()) {
            if (!population.canRemove(animal) || animal.distanceToSqr(villager) > CommonConfig.scanRadius * CommonConfig.scanRadius
                    || claimed.containsKey(animal.getUUID()) || tending.containsKey(animal.getUUID())
                    || !filter.contains(EntityType.getKey(animal.getType())) || butchery.containsPosition(animal.blockPosition())) {
                continue;
            }
            if (!products.needed(animal).isEmpty()) {
                return animal;
            }
            if (fallback == null && population.canCull(animal)) {
                fallback = animal;
            }
        }
        return fallback;
    }

    @Override
    public Set<MemoryModuleType<?>> requires() {
        return ImmutableSet.of(MemoryModuleTypes.FOUND_ENTITY.get(), MemoryModuleTypes.ALREADY_SCANNED_PENS.get(),
                MemoryModuleTypes.VILLAGE.get(), MemoryModuleTypes.WORK_ZONE.get(), MemoryModuleTypes.GATHERING_ORDER.get());
    }
}
