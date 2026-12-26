package org.sosly.villagetale.entity.ai.behavior;

import java.util.Map;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.animal.Animal;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.entity.Villager;

abstract class AnimalWork extends PhysicalWork {
    private static final float TENDING_EXHAUSTION = 0.4F;
    private static final float TENDING_DAMAGE = 2.0F;

    AnimalWork(String identifier, Map<MemoryModuleType<?>, MemoryStatus> memories) {
        super(identifier, memories);
    }

    protected final boolean finishAction(Villager villager, Animal animal) {
        if (villager.distanceToSqr(animal) > CommonConfig.interactionDistance * CommonConfig.interactionDistance) {
            villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(animal.blockPosition(), 0.5f, 2));
            return false;
        }

        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        workTicks++;
        if (workTicks == duration) {
            return true;
        }
        if (workTicks % 10 == 0) {
            villager.getLookControl().setLookAt(animal);
            villager.swing(InteractionHand.MAIN_HAND);
        }
        return false;
    }

    protected final boolean tendingSucceeds(Villager villager, Animal animal) {
        applyWorkExhaustion(villager, TENDING_EXHAUSTION);
        if (succeeds(villager)) {
            return true;
        }
        villager.hurt(villager.damageSources().mobAttack(animal), TENDING_DAMAGE);
        return false;
    }
}
