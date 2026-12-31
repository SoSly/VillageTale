package org.sosly.villagetale.entity.ai.sensor;

import com.google.common.collect.ImmutableSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShearsItem;
import org.jetbrains.annotations.NotNull;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.capability.VillageAttachments;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.NBTTags;
import org.sosly.villagetale.data.Production;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.GatheringOrder;
import org.sosly.villagetale.entity.ai.behavior.ShearAnimal;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.zone.PenPopulation;
import org.sosly.villagetale.zone.type.Pen;

public class WhichAnimalsNeedTending extends VillagerSensor {

    public WhichAnimalsNeedTending() {
        super("which_animals_need_tending", 200);
    }

    @Override
    protected void doTick(ServerLevel level, Villager villager) {
        if (villager.getVillage().isEmpty()) {
            return;
        }

        if (!villager.getBrain().hasMemoryValue(MemoryModuleTypes.WORK_ZONE.get())) {
            return;
        }

        IVillageCapability village = VillagesHelper.getVillageCapability(level, villager.getVillage().get());
        if (village == null) {
            return;
        }

        Optional<IVillageZone> workZone = village.getZones()
            .stream()
            .filter(z -> z.getUUID().equals(villager.getBrain().getMemory(MemoryModuleTypes.WORK_ZONE.get()).orElse(null)))
            .filter(z -> z.getType().getID().equals(Pen.ID))
            .findFirst();

        if (workZone.isEmpty()) {
            return;
        }

        IVillageZone pen = workZone.get();
        if (pen.getEntityTypeFilter().isEmpty()) {
            return;
        }

        PenPopulation population = new PenPopulation(level, pen);
        long currentTime = level.getGameTime();

        villager.getBrain().eraseMemory(MemoryModuleTypes.MILKABLE_ANIMAL.get());
        villager.getBrain().eraseMemory(MemoryModuleTypes.PLUCKABLE_ANIMAL.get());
        villager.getBrain().eraseMemory(MemoryModuleTypes.SHEARABLE_ANIMAL.get());
        villager.getBrain().eraseMemory(MemoryModuleTypes.BREEDABLE_ANIMAL.get());

        Production production = village.getProduction();
        var claimed = pen.getActiveEntityClaims(currentTime);
        List<Tending> work = new ArrayList<>();
        boolean bucket = production.targets().isEmpty() || !InventoryHelper.getItem(villager, stack -> stack.is(Items.BUCKET)).isEmpty();
        boolean shears = production.targets().isEmpty() || !InventoryHelper.getItem(villager, stack -> stack.getItem() instanceof ShearsItem).isEmpty();
        for (Animal animal : population.animals()) {
            if (animal.distanceToSqr(villager) > CommonConfig.scanRadius * CommonConfig.scanRadius) {
                continue;
            }

            if (animal.isBaby()) {
                continue;
            }
            if (animal.canFallInLove() && !animal.isInLove() && population.canBreed(animal.getType())) {
                villager.getBrain().setMemoryWithExpiry(MemoryModuleTypes.BREEDABLE_ANIMAL.get(), animal, 200);
            }
            if (claimed.containsKey(animal.getUUID())) {
                continue;
            }
            if (animal instanceof Chicken chicken && isPluckable(chicken, currentTime)) {
                work.add(new Tending(MemoryModuleTypes.PLUCKABLE_ANIMAL.get(), chicken, Items.FEATHER));
            }
            if (bucket && (animal instanceof Cow || animal instanceof MushroomCow || animal instanceof Goat) && isMilkable(animal, currentTime)) {
                work.add(new Tending(MemoryModuleTypes.MILKABLE_ANIMAL.get(), animal, Items.MILK_BUCKET));
            }
            if (shears && animal instanceof Sheep sheep && !sheep.isSheared()) {
                work.add(new Tending(MemoryModuleTypes.SHEARABLE_ANIMAL.get(), sheep, ShearAnimal.getWoolItem(sheep.getColor())));
            }
        }
        for (Tending job : GatheringOrder.preferred(work, task -> GatheringOrder.item(task.product()), production, currentTime)) {
            villager.getBrain().setMemoryWithExpiry(job.memory(), job.animal(), 200);
        }

        observe(level, villager, "pluck", villager.getBrain().hasMemoryValue(MemoryModuleTypes.PLUCKABLE_ANIMAL.get()) ? "can_pluck" : "cannot_pluck");
        observe(level, villager, "milk", villager.getBrain().hasMemoryValue(MemoryModuleTypes.MILKABLE_ANIMAL.get()) ? "can_milk" : "cannot_milk");
        observe(level, villager, "shear", villager.getBrain().hasMemoryValue(MemoryModuleTypes.SHEARABLE_ANIMAL.get()) ? "can_shear" : "cannot_shear");
        observe(level, villager, "breed", villager.getBrain().hasMemoryValue(MemoryModuleTypes.BREEDABLE_ANIMAL.get()) ? "can_breed" : "cannot_breed");
    }

    private record Tending(MemoryModuleType<Entity> memory, Animal animal, Item product) {}

    private boolean isPluckable(Chicken chicken, long currentTime) {
        CompoundTag tag = VillageAttachments.cooldowns(chicken);
        if (!tag.contains(NBTTags.PLUCK_COOLDOWN)) {
            return true;
        }
        
        long lastPluckTime = tag.getLong(NBTTags.PLUCK_COOLDOWN);
        return currentTime - lastPluckTime >= CommonConfig.pluckCooldownTicks;
    }
    
    private boolean isMilkable(Animal animal, long currentTime) {
        CompoundTag tag = VillageAttachments.cooldowns(animal);
        if (!tag.contains(NBTTags.MILK_COOLDOWN)) {
            return true;
        }
        
        long lastMilkTime = tag.getLong(NBTTags.MILK_COOLDOWN);
        return currentTime - lastMilkTime >= CommonConfig.milkCooldownTicks;
    }

    @Override
    public @NotNull Set<MemoryModuleType<?>> requires() {
        return ImmutableSet.of(
            MemoryModuleTypes.WORK_ZONE.get(),
            MemoryModuleTypes.PLUCKABLE_ANIMAL.get(),
            MemoryModuleTypes.MILKABLE_ANIMAL.get(),
            MemoryModuleTypes.SHEARABLE_ANIMAL.get(),
            MemoryModuleTypes.BREEDABLE_ANIMAL.get()
        );
    }
}
