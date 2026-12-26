package org.sosly.villagetale.entity.ai.sensor;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.HurtBySensor;

public class VillagerHurtBySensor extends HurtBySensor {
    @Override
    protected void doTick(ServerLevel level, LivingEntity entity) {
        super.doTick(level, entity);
        Brain<?> brain = entity.getBrain();
        if (brain.getMemory(MemoryModuleType.HURT_BY).filter(source -> source.is(DamageTypes.STARVE)).isPresent()) {
            brain.eraseMemory(MemoryModuleType.HURT_BY);
        }
    }
}
