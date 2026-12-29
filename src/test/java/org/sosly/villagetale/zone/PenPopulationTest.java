package org.sosly.villagetale.zone;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.profession.professions.Butcher;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.shape.Route;
import org.sosly.villagetale.zone.type.Pen;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PenPopulationTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void babiesUseAdultSpaceAndOffspringMustFitExactlyOrBetter() {
        Zone pen = pen(5);
        Animal calf = animal(EntityType.COW, 0);
        when(calf.isBaby()).thenReturn(true);
        PenPopulation herd = scan(pen, calf, animal(EntityType.COW, 1));
        assertTrue(herd.canBreed(EntityType.CHICKEN));
        assertFalse(herd.canBreed(EntityType.COW));
        assertFalse(herd.canBreed(EntityType.HORSE));
        herd = scan(pen, calf, animal(EntityType.CHICKEN, 1));
        assertTrue(herd.canBreed(EntityType.COW));
        assertFalse(herd.canBreed(EntityType.HORSE));
        assertTrue(scan(pen, calf).canBreed(EntityType.HORSE));
    }

    @Test
    void emptyRoutesAndUnconfiguredFiltersHaveNoTargets() {
        Zone pen = pen(5);
        pen.setShape(new Route());
        assertTrue(scan(pen).animals().isEmpty());
        pen = pen(5);
        pen.setEntityTypeFilter(Set.of());
        assertTrue(scan(pen, animal(EntityType.COW, 0)).animals().isEmpty());
    }

    @Test
    void countsFilteredAnimalsBeyondScanRadiusButNotOutsidePen() {
        Zone pen = pen(50);
        pen.setConfiguration(Pen.BREEDING_LIMIT, 2);
        Animal cow = animal(EntityType.COW, 0);
        Animal chicken = animal(EntityType.CHICKEN, 49);
        when(chicken.isBaby()).thenReturn(true);
        assertFalse(scan(pen, cow, chicken).canBreed(EntityType.COW));
        assertTrue(scan(pen, cow, animal(EntityType.SHEEP, 1), animal(EntityType.COW, 50)).canBreed(EntityType.COW));
    }

    @Test
    void cullingIsStrictlyAboveTotalLimitAndProtectsTwoPerSpecies() {
        Zone pen = pen(30);
        Animal cow = animal(EntityType.COW, 0);
        Animal chicken = animal(EntityType.CHICKEN, 1);
        Animal chick = animal(EntityType.CHICKEN, 2);
        when(chick.isBaby()).thenReturn(true);
        Animal[] animals = {cow, animal(EntityType.COW, 3), chicken, chick, animal(EntityType.CHICKEN, 29)};
        pen.setConfiguration(Pen.CULLING_LIMIT, 5);
        PenPopulation atLimit = scan(pen, animals);
        assertFalse(atLimit.canCull(chicken));
        assertTrue(atLimit.canRemove(chicken));
        assertFalse(atLimit.canRemove(chick));
        assertFalse(atLimit.canRemove(cow));
        pen.setConfiguration(Pen.CULLING_LIMIT, 4);
        PenPopulation herd = scan(pen, animals);
        assertTrue(herd.canCull(chicken));
        assertFalse(herd.canCull(chick));
        assertFalse(herd.canCull(cow));
        assertTrue(herd.canBreed(EntityType.CHICKEN));
    }

    @Test
    void butcherAlreadyLeadingOneAwayProtectsTheRemainingPair() {
        Zone pen = pen(10);
        pen.setConfiguration(Pen.CULLING_LIMIT, 1);
        Villager butcher = mock(Villager.class);
        when(butcher.getProfession()).thenReturn(new Butcher());
        Animal leaving = animal(EntityType.COW, 0);
        when(leaving.getLeashHolder()).thenReturn(butcher);
        Animal cow = animal(EntityType.COW, 1);
        assertFalse(scan(pen, leaving, cow, animal(EntityType.COW, 2)).canRemove(cow));
    }

    private Zone pen(int width) {
        Box shape = new Box(new AABB(0, 0, 0, width, 4, 1));
        Zone pen = new Zone(null, UUID.randomUUID(), null, 1, shape, new Pen());
        pen.setEntityTypeFilter(Set.of(EntityType.getKey(EntityType.COW), EntityType.getKey(EntityType.CHICKEN)));
        return pen;
    }

    private Animal animal(EntityType<?> type, int x) {
        Animal animal = mock(Animal.class);
        doReturn(type).when(animal).getType();
        when(animal.isAlive()).thenReturn(true);
        when(animal.blockPosition()).thenReturn(new BlockPos(x, 1, 0));
        return animal;
    }

    private PenPopulation scan(Zone pen, Animal... animals) {
        ServerLevel level = mock(ServerLevel.class);
        when(level.getEntitiesOfClass(eq(Animal.class), eq(pen.getShape().getBounds()), any())).thenAnswer(call -> {
            Predicate<Animal> filter = call.getArgument(2);
            return List.of(animals).stream().filter(filter).toList();
        });
        return new PenPopulation(level, pen);
    }
}
