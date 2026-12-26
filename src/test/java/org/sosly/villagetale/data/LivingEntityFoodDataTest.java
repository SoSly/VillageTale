package org.sosly.villagetale.data;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LivingEntityFoodDataTest {
    private final LivingEntity entity = mock(LivingEntity.class);
    private final ServerLevel level = mock(ServerLevel.class);
    private final GameRules rules = mock(GameRules.class);
    private final DamageSource starvation = mock(DamageSource.class);
    private VillagerStats stats;
    private LivingEntityFoodData foodData;

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void setUp() {
        DamageSources sources = mock(DamageSources.class);
        when(sources.starve()).thenReturn(starvation);
        when(entity.damageSources()).thenReturn(sources);
        when(entity.level()).thenReturn(level);
        when(level.getDifficulty()).thenReturn(Difficulty.NORMAL);
        when(level.getGameRules()).thenReturn(rules);
        when(rules.getBoolean(GameRules.RULE_NATURAL_REGENERATION)).thenReturn(true);
        when(entity.getHealth()).thenReturn(15.0F);
        when(entity.getMaxHealth()).thenReturn(20.0F);
        stats = new VillagerStats();
        foodData = new LivingEntityFoodData(stats);
    }

    @Test
    void exhaustionGainUsesCurrentEndurance() {
        foodData.addExhaustion(24.0F);
        assertEquals(23.28F, foodData.getExhaustionLevel());

        foodData.setExhaustion(0.0F);
        stats.setEndurance(20);
        foodData.addExhaustion(24.0F);
        assertEquals(9.6F, foodData.getExhaustionLevel());
    }

    @Test
    void exhaustionReloadsWithoutScalingAgain() {
        stats.setEndurance(20);
        foodData.addExhaustion(10.0F);
        CompoundTag tag = new CompoundTag();
        foodData.addAdditionalSaveData(tag);

        LivingEntityFoodData reloaded = new LivingEntityFoodData(stats);
        reloaded.readAdditionalSaveData(tag);
        assertEquals(4.0F, reloaded.getExhaustionLevel());
        reloaded.addExhaustion(10.0F);
        assertEquals(8.0F, reloaded.getExhaustionLevel());
    }

    @Test
    void saturatedHealingScalesWithSaturationAndIgnoresEndurance() {
        stats.setEndurance(20);
        foodData.setSaturation(3.0F);
        tick(9);
        verify(entity, never()).heal(anyFloat());
        tick(1);
        verify(entity).heal(0.5F);
        assertEquals(3.0F, foodData.getExhaustionLevel());
    }

    @Test
    void saturatedHealingCapsAtOneHealthAndResumesAfterReload() {
        foodData.setSaturation(12.0F);
        foodData.setExhaustion(1.5F);
        tick(9);
        reload();
        assertEquals(12.0F, foodData.getSaturationLevel());
        assertEquals(1.5F, foodData.getExhaustionLevel());
        tick(1);
        verify(entity).heal(1.0F);
        assertEquals(7.5F, foodData.getExhaustionLevel());
    }

    @Test
    void slowHealingAtEighteenCostsSixExhaustionRegardlessOfEndurance() {
        stats.setEndurance(20);
        foodData.setFoodLevel(18);
        tick(79);
        verify(entity, never()).heal(anyFloat());
        tick(1);
        verify(entity).heal(1.0F);
        assertEquals(6.0F, foodData.getExhaustionLevel());
    }

    @Test
    void losingLastSaturationBeforeHealingKeepsProgressAtSlowRate() {
        foodData.setSaturation(1.0F);
        tick(9);
        foodData.setExhaustion(5.0F);
        tick(70);
        verify(entity, never()).heal(anyFloat());
        tick(1);
        verify(entity).heal(1.0F);
        assertEquals(7.0F, foodData.getExhaustionLevel());
    }

    @Test
    void disablingNaturalRegenerationResetsProgress() {
        tick(9);
        when(rules.getBoolean(GameRules.RULE_NATURAL_REGENERATION)).thenReturn(false);
        tick(80);
        when(rules.getBoolean(GameRules.RULE_NATURAL_REGENERATION)).thenReturn(true);
        tick(9);
        verify(entity, never()).heal(anyFloat());
        assertEquals(0.0F, foodData.getExhaustionLevel());
        tick(1);
        verify(entity).heal(5.0F / 6.0F);
    }

    @Test
    void fullHealthAndZeroHealthNeverRegenerate() {
        when(entity.getHealth()).thenReturn(20.0F);
        tick(80);
        when(entity.getHealth()).thenReturn(0.0F);
        tick(80);
        verify(entity, never()).heal(anyFloat());
        assertEquals(0.0F, foodData.getExhaustionLevel());
    }

    @Test
    void peacefulRequiresFoodAndDrainsHungerWithoutFreeRecovery() {
        when(level.getDifficulty()).thenReturn(Difficulty.PEACEFUL);
        foodData.setFoodLevel(18);
        foodData.setSaturation(0.0F);
        foodData.setExhaustion(5.0F);
        tick(80);
        assertEquals(17, foodData.getFoodLevel());
        verify(entity, never()).heal(anyFloat());
        foodData.setFoodLevel(18);
        tick(80);
        verify(entity).heal(1.0F);
        assertEquals(7.0F, foodData.getExhaustionLevel());
    }

    @Test
    void starvationContinuesAcrossReloadEvenWithRegenerationDisabled() {
        when(rules.getBoolean(GameRules.RULE_NATURAL_REGENERATION)).thenReturn(false);
        foodData.setFoodLevel(1);
        foodData.setSaturation(0.0F);
        foodData.setExhaustion(5.0F);
        tick(79);
        reload();
        assertEquals(0, foodData.getFoodLevel());
        verify(entity, never()).hurt(any(), anyFloat());
        tick(1);
        verify(entity).hurt(starvation, 1.0F);
        tick(80);
        verify(entity, times(2)).hurt(starvation, 1.0F);
    }

    @Test
    void peacefulStarvationOnlyDamagesAboveTenHealth() {
        assertStarvationThreshold(Difficulty.PEACEFUL, 10.0F);
    }

    @Test
    void easyStarvationOnlyDamagesAboveTenHealth() {
        assertStarvationThreshold(Difficulty.EASY, 10.0F);
    }

    @Test
    void normalStarvationOnlyDamagesAboveOneHealth() {
        assertStarvationThreshold(Difficulty.NORMAL, 1.0F);
    }

    @Test
    void hardStarvationCanKill() {
        when(level.getDifficulty()).thenReturn(Difficulty.HARD);
        when(entity.getHealth()).thenReturn(1.0F);
        foodData.setFoodLevel(0);
        tick(80);
        verify(entity).hurt(starvation, 1.0F);
    }

    private void assertStarvationThreshold(Difficulty difficulty, float threshold) {
        when(level.getDifficulty()).thenReturn(difficulty);
        when(entity.getHealth()).thenReturn(threshold);
        foodData.setFoodLevel(0);
        tick(80);
        verify(entity, never()).hurt(any(), anyFloat());
        when(entity.getHealth()).thenReturn(threshold + 1.0F);
        tick(80);
        verify(entity).hurt(starvation, 1.0F);
    }

    private void tick(int count) {
        for (int i = 0; i < count; i++) {
            foodData.tick(entity);
        }
    }

    private void reload() {
        CompoundTag tag = new CompoundTag();
        foodData.addAdditionalSaveData(tag);
        foodData = new LivingEntityFoodData(stats);
        foodData.readAdditionalSaveData(tag);
    }

    @Test
    void testTickDoesNothingWhenExhaustionBelowThreshold() {
        foodData.setExhaustion(3.0F);
        foodData.setFoodLevel(10);
        foodData.setSaturation(5.0F);

        foodData.tick(entity);

        assertEquals(3.0F, foodData.getExhaustionLevel());
        assertEquals(10, foodData.getFoodLevel());
        assertEquals(5.0F, foodData.getSaturationLevel());
    }

    @Test
    void testTickDoesNothingWhenExhaustionAtThreshold() {
        foodData.setExhaustion(4.0F);
        foodData.setFoodLevel(10);
        foodData.setSaturation(5.0F);

        foodData.tick(entity);

        assertEquals(4.0F, foodData.getExhaustionLevel());
        assertEquals(10, foodData.getFoodLevel());
        assertEquals(5.0F, foodData.getSaturationLevel());
    }

    @Test
    void testTickDrainsSaturationWhenExhaustionAboveThreshold() {
        foodData.setExhaustion(5.0F);
        foodData.setFoodLevel(10);
        foodData.setSaturation(5.0F);

        foodData.tick(entity);

        assertEquals(1.0F, foodData.getExhaustionLevel());
        assertEquals(10, foodData.getFoodLevel());
        assertEquals(4.0F, foodData.getSaturationLevel());
    }

    @Test
    void testTickDrainsFoodLevelWhenSaturationIsZero() {
        foodData.setExhaustion(5.0F);
        foodData.setFoodLevel(10);
        foodData.setSaturation(0.0F);

        foodData.tick(entity);

        assertEquals(1.0F, foodData.getExhaustionLevel());
        assertEquals(9, foodData.getFoodLevel());
        assertEquals(0.0F, foodData.getSaturationLevel());
    }

    @Test
    void testTickDoesNotDrainFoodLevelBelowZero() {
        foodData.setExhaustion(5.0F);
        foodData.setFoodLevel(0);
        foodData.setSaturation(0.0F);

        foodData.tick(entity);

        assertEquals(1.0F, foodData.getExhaustionLevel());
        assertEquals(0, foodData.getFoodLevel());
        assertEquals(0.0F, foodData.getSaturationLevel());
    }

    @Test
    void testTickDoesNotDrainSaturationBelowZero() {
        foodData.setExhaustion(5.0F);
        foodData.setFoodLevel(10);
        foodData.setSaturation(0.5F);

        foodData.tick(entity);

        assertEquals(1.0F, foodData.getExhaustionLevel());
        assertEquals(10, foodData.getFoodLevel());
        assertEquals(0.0F, foodData.getSaturationLevel());
    }

    @Test
    void testMultipleTicksDrainSaturationThenFood() {
        foodData.setExhaustion(10.0F);
        foodData.setFoodLevel(20);
        foodData.setSaturation(2.0F);

        foodData.tick(entity);
        assertEquals(6.0F, foodData.getExhaustionLevel());
        assertEquals(20, foodData.getFoodLevel());
        assertEquals(1.0F, foodData.getSaturationLevel());

        foodData.tick(entity);
        assertEquals(2.0F, foodData.getExhaustionLevel());
        assertEquals(20, foodData.getFoodLevel());
        assertEquals(0.0F, foodData.getSaturationLevel());

        foodData.setExhaustion(5.0F);
        foodData.tick(entity);
        assertEquals(1.0F, foodData.getExhaustionLevel());
        assertEquals(19, foodData.getFoodLevel());
        assertEquals(0.0F, foodData.getSaturationLevel());
    }
}
