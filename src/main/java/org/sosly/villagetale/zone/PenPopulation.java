package org.sosly.villagetale.zone;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.profession.professions.Butcher;
import org.sosly.villagetale.zone.type.Pen;

public final class PenPopulation {
    private static final int PROTECTED_PER_SPECIES = 2;

    private final List<Animal> animals;
    private final Map<EntityType<?>, Integer> remainingByType = new HashMap<>();
    private final int breedingLimit;
    private final int cullingLimit;
    private int remainingCount;
    private int availableSpace;

    public PenPopulation(ServerLevel level, IVillageZone pen) {
        availableSpace = pen.getShape().getHorizontalArea();
        Set<ResourceLocation> filter = pen.getEntityTypeFilter();
        if (availableSpace < 1 || filter.isEmpty()) {
            animals = List.of();
            breedingLimit = 0;
            cullingLimit = 0;
            return;
        }
        animals = level.getEntitiesOfClass(Animal.class, pen.getShape().getBounds(),
                animal -> animal.isAlive() && pen.containsPosition(animal.blockPosition())
                        && filter.contains(EntityType.getKey(animal.getType())));
        breedingLimit = pen.getConfiguration(Pen.BREEDING_LIMIT);
        cullingLimit = pen.getConfiguration(Pen.CULLING_LIMIT);
        for (Animal animal : animals) {
            availableSpace -= spaceFor(animal.getType());
            if (animal.getLeashHolder() instanceof Villager villager && Butcher.ID.equals(villager.getProfession().getID())) {
                continue;
            }
            remainingCount++;
            remainingByType.merge(animal.getType(), 1, Integer::sum);
        }
    }

    public List<Animal> animals() {
        return animals;
    }

    public boolean canBreed(EntityType<?> type) {
        return animals.size() < breedingLimit && availableSpace >= spaceFor(type);
    }

    public boolean canCull(Animal animal) {
        return remainingCount > cullingLimit && canRemove(animal);
    }

    public boolean canRemove(Animal animal) {
        return remainingByType.getOrDefault(animal.getType(), 0) > PROTECTED_PER_SPECIES
                && !animal.isBaby() && animal.getLeashHolder() == null;
    }

    private static int spaceFor(EntityType<?> type) {
        return (int) Math.ceil(type.getWidth() * 2);
    }
}
