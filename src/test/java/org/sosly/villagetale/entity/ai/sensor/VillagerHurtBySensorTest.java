package org.sosly.villagetale.entity.ai.sensor;

import com.mojang.serialization.Dynamic;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.entity.Villager;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VillagerHurtBySensorTest {
    private final ServerLevel level = mock(ServerLevel.class);
    private final Villager villager = mock(Villager.class);
    private final LivingEntity attacker = mock(LivingEntity.class);
    private final VillagerHurtBySensor sensor = new VillagerHurtBySensor();
    private Brain<Villager> brain;

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void setUp() {
        CompoundTag tag = new CompoundTag();
        tag.put("memories", new CompoundTag());
        brain = Brain.<Villager>provider(List.of(MemoryModuleType.HURT_BY, MemoryModuleType.HURT_BY_ENTITY,
            MemoryModuleType.NEAREST_HOSTILE), List.of()).makeBrain(new Dynamic<>(NbtOps.INSTANCE, tag));
        when(villager.getBrain()).thenReturn(brain);
        when(attacker.isAlive()).thenReturn(true);
        when(attacker.level()).thenReturn(level);
    }

    @Test
    void starvationDoesNotSupplyPanicMemoryOrClearRealThreats() {
        DamageSource starvation = mock(DamageSource.class);
        when(starvation.is(DamageTypes.STARVE)).thenReturn(true);
        when(villager.getLastDamageSource()).thenReturn(starvation);
        brain.setMemory(MemoryModuleType.HURT_BY_ENTITY, attacker);
        brain.setMemory(MemoryModuleType.NEAREST_HOSTILE, attacker);

        sensor.doTick(level, villager);

        assertFalse(brain.hasMemoryValue(MemoryModuleType.HURT_BY));
        assertSame(attacker, brain.getMemory(MemoryModuleType.HURT_BY_ENTITY).orElseThrow());
        assertSame(attacker, brain.getMemory(MemoryModuleType.NEAREST_HOSTILE).orElseThrow());
    }

    @Test
    void attacksStillSupplyBothPanicMemories() {
        DamageSource attack = mock(DamageSource.class);
        when(attack.getEntity()).thenReturn(attacker);
        when(villager.getLastDamageSource()).thenReturn(attack);

        sensor.doTick(level, villager);

        assertSame(attack, brain.getMemory(MemoryModuleType.HURT_BY).orElseThrow());
        assertSame(attacker, brain.getMemory(MemoryModuleType.HURT_BY_ENTITY).orElseThrow());
    }
}
