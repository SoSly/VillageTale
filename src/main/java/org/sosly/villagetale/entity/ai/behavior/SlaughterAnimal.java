package org.sosly.villagetale.entity.ai.behavior;

import com.google.common.collect.ImmutableMap;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.entity.ai.GatheringOrder;
import org.sosly.villagetale.entity.ai.ToolReplacements;
import org.sosly.villagetale.helper.InventoryHelper;
import org.sosly.villagetale.helper.VillagesHelper;

public class SlaughterAnimal extends AnimalWork {
    private static final int MINIMUM_DURATION = 20;
    private static final float FAILURE_DAMAGE = 4.0F;
    private static final float WORK_EXHAUSTION = 0.6f;

    private boolean claimed;
    private Animal targetAnimal;
    private UUID animalId;
    private IVillageZone butchery;

    public SlaughterAnimal() {
        super("slaughter_animal", ImmutableMap.of(
                MemoryModuleTypes.WORK_ZONE.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.SLAUGHTERABLE_ENTITY.get(), MemoryStatus.VALUE_PRESENT,
                MemoryModuleTypes.BUSY.get(), MemoryStatus.VALUE_ABSENT
        ));
    }

    @Override
    protected boolean checkExtraStartConditions(@NotNull ServerLevel level, @NotNull Villager villager) {
        if (InventoryHelper.getItem(villager, stack -> stack.getItem() instanceof AxeItem).isEmpty()) {
            return false;
        }

        IVillageZone zone = VillagesHelper.getWorkplaceZone(level, villager);
        if (zone == null) {
            return false;
        }

        Optional<Entity> slaughterableMemory = villager.getBrain().getMemory(MemoryModuleTypes.SLAUGHTERABLE_ENTITY.get());
        if (slaughterableMemory.isEmpty() || !(slaughterableMemory.get() instanceof Animal)) {
            return false;
        }

        Animal animal = (Animal) slaughterableMemory.get();
        if (!animal.isAlive() || animal.isBaby()) {
            return false;
        }

        if (!zone.containsPosition(animal.blockPosition())) {
            return false;
        }

        this.butchery = zone;
        return true;
    }

    @Override
    protected void onStart(@NotNull ServerLevel level, Villager villager, long gameTime) {
        Optional<Entity> slaughterableMemory = villager.getBrain().getMemory(MemoryModuleTypes.SLAUGHTERABLE_ENTITY.get());
        if (slaughterableMemory.isEmpty() || !(slaughterableMemory.get() instanceof Animal)) {
            return;
        }

        Animal animal = (Animal) slaughterableMemory.get();
        if (!butchery.containsPosition(animal.blockPosition())) {
            return;
        }

        int reservation = startWork(gameTime, slaughterTicks(villager, animal));
        if (!GatheringOrder.acceptDelivery(villager, butchery, animal)
                && !GatheringOrder.claimSlaughter(level, villager, butchery, animal, reservation)) {
            return;
        }

        targetAnimal = animal;
        animalId = animal.getUUID();
        claimed = true;

        ItemStack axe = InventoryHelper.getItem(villager, stack -> stack.getItem() instanceof AxeItem);
        if (axe.isEmpty()) {
            GatheringOrder.cancel(villager);
            butchery.release(animalId);
            claimed = false;
            return;
        }

        markBusy(villager, reservation);
        villager.equipWorkItem(axe);
        villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET,
                new WalkTarget(targetAnimal.blockPosition(), 0.5f, 2));
    }

    static int slaughterTicks(Villager villager, Animal animal) {
        double hearts = Math.ceil(animal.getHealth()) / 2.0;
        return multiActionTicks(villager, hearts, MINIMUM_DURATION);
    }

    @Override
    protected boolean canStillUse(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        if (!claimed || targetAnimal == null || !targetAnimal.isAlive()) {
            return false;
        }

        if (targetAnimal.isBaby() || !butchery.containsPosition(villager.blockPosition())) {
            return false;
        }

        if (!(villager.getMainHandItem().getItem() instanceof AxeItem)) {
            return false;
        }

        return workTicks < duration;
    }

    @Override
    protected void tick(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        if (!claimed || targetAnimal == null || !targetAnimal.isAlive()) {
            return;
        }

        if (!finishAction(villager, targetAnimal)) {
            return;
        }

        GatheringOrder.cancel(villager);
        ItemStack axe = villager.getMainHandItem();
        if (!(axe.getItem() instanceof AxeItem)) {
            return;
        }

        boolean success = succeeds(villager);
        if (success) {
            DamageSource damageSource = level.damageSources().mobAttack(villager);
            targetAnimal.hurt(damageSource, Float.MAX_VALUE);
        } else {
            targetAnimal.setHealth(targetAnimal.getHealth() / 2.0F);
        }
        axe.hurtAndBreak(1, villager, v -> v.broadcastBreakEvent(InteractionHand.MAIN_HAND));
        ToolReplacements.afterUse(level, villager, axe);
        applyWorkExhaustion(villager, WORK_EXHAUSTION);
        if (!success) {
            villager.hurt(level.damageSources().mobAttack(targetAnimal), FAILURE_DAMAGE);
            VillagerPanicTrigger.panic(villager);
        }
    }

    @Override
    protected void onStop(@NotNull ServerLevel level, @NotNull Villager villager, long gameTime) {
        if (claimed && animalId != null) {
            GatheringOrder.cancel(villager);
            butchery.release(animalId);
        }

        claimed = false;
        targetAnimal = null;
        animalId = null;

        villager.getBrain().eraseMemory(MemoryModuleTypes.BUSY.get());
        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        villager.getBrain().eraseMemory(MemoryModuleTypes.SLAUGHTERABLE_ENTITY.get());
    }
}
