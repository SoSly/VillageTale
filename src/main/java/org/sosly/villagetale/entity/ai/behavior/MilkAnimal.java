package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.capability.VillageAttachments;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.NBTTags;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.GatheringOrder;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.helper.VillagesHelper;

public class MilkAnimal extends AnimalWork {
    private boolean claimed;
    private Animal targetAnimal;
    private UUID animalId;
    private IVillageZone workplace;

    public MilkAnimal() {
        super("milk_animal", ImmutableMap.of(
                MemoryModuleTypes.WORK_ZONE.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.MILKABLE_ANIMAL.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT
        ));
    }

    @Override
    protected boolean checkExtraStartConditions(@NotNull ServerLevel level, @NotNull Villager villager) {
        if (InventoryHelper.getItem(villager, stack -> stack.is(Items.BUCKET)).isEmpty()) {
            return false;
        }

        IVillageZone zone = VillagesHelper.getWorkplaceZone(level, villager);
        if (zone == null) {
            return false;
        }

        if (!zone.containsPosition(villager.blockPosition())) {
            return false;
        }

        Optional<Entity> milkableMemory = villager.getBrain().getMemory(MemoryModuleTypes.MILKABLE_ANIMAL.get());
        if (milkableMemory.isEmpty() || !(milkableMemory.get() instanceof Animal)) {
            return false;
        }

        Animal animal = (Animal) milkableMemory.get();
        if (!animal.isAlive() || animal.isBaby()) {
            return false;
        }

        if (!(animal instanceof Cow || animal instanceof MushroomCow || animal instanceof Goat)) {
            return false;
        }

        if (!isMilkable(animal, level.getGameTime())) {
            return false;
        }

        this.workplace = zone;
        return true;
    }

    @Override
    protected void onStart(@NotNull ServerLevel level, Villager villager, long gameTime) {
        Optional<Entity> milkableMemory = villager.getBrain().getMemory(MemoryModuleTypes.MILKABLE_ANIMAL.get());
        if (milkableMemory.isEmpty() || !(milkableMemory.get() instanceof Animal)) {
            return;
        }

        Animal animal = (Animal) milkableMemory.get();
        if (!workplace.containsPosition(animal.blockPosition())) {
            return;
        }

        int reservation = startWork(gameTime, actionTicks(villager));
        if (!claimTending(level, villager, workplace, animal, reservation, Items.MILK_BUCKET)) {
            return;
        }

        targetAnimal = animal;
        animalId = animal.getUUID();
        claimed = true;

        ItemStack bucket = InventoryHelper.getItem(villager, stack -> stack.is(Items.BUCKET));
        if (bucket.isEmpty()) {
            GatheringOrder.cancel(villager);
            workplace.release(animalId);
            claimed = false;
            return;
        }

        markBusy(villager, reservation);
        villager.equipWorkItem(bucket);
        villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET,
            new WalkTarget(targetAnimal.blockPosition(), 0.5f, 2));
    }

    @Override
    protected boolean canStillUse(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        if (!claimed || targetAnimal == null || !targetAnimal.isAlive()) {
            return false;
        }

        if (!workplace.containsPosition(villager.blockPosition())) {
            return false;
        }

        if (!villager.getMainHandItem().is(Items.BUCKET)) {
            return false;
        }

        return workTicks < duration;
    }

    @Override
    protected void tick(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        if (!claimed || targetAnimal == null) {
            return;
        }

        if (!finishAction(villager, targetAnimal)) {
            return;
        }

        GatheringOrder.cancel(villager);
        ItemStack bucket = villager.getMainHandItem();
        if (!bucket.is(Items.BUCKET) || !tendingSucceeds(villager, targetAnimal)) {
            return;
        }

        bucket.shrink(1);
        villager.storeWorkOutput(new ItemStack(Items.MILK_BUCKET));
        CompoundTag tag = VillageAttachments.cooldowns(targetAnimal);
        tag.putLong(NBTTags.MILK_COOLDOWN, gameTime);
        level.playSound(null, targetAnimal.blockPosition(), getMilkSound(), SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    @Override
    protected void onStop(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        if (claimed && animalId != null) {
            GatheringOrder.cancel(villager);
            workplace.release(animalId);
        }

        claimed = false;
        targetAnimal = null;
        animalId = null;

        villager.getBrain().eraseMemory(MemoryModuleTypes.BUSY.get());
        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        villager.getBrain().eraseMemory(MemoryModuleTypes.MILKABLE_ANIMAL.get());
    }

    private boolean isMilkable(Animal animal, long currentTime) {
        CompoundTag tag = VillageAttachments.cooldowns(animal);
        if (!tag.contains(NBTTags.MILK_COOLDOWN)) {
            return true;
        }

        long lastMilkTime = tag.getLong(NBTTags.MILK_COOLDOWN);
        return currentTime - lastMilkTime >= CommonConfig.milkCooldownTicks;
    }

    private SoundEvent getMilkSound() {
        if (targetAnimal instanceof Goat) {
            return SoundEvents.GOAT_SCREAMING_MILK;
        }
        return SoundEvents.COW_MILK;
    }
}
