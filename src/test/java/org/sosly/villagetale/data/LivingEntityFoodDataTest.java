package org.sosly.villagetale.data;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LivingEntityFoodDataTest {
    private VillagerStats stats;
    private LivingEntityFoodData foodData;

    @BeforeEach
    void setUp() {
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
    void testTickDoesNothingWhenExhaustionBelowThreshold() {
        foodData.setExhaustion(3.0F);
        foodData.setFoodLevel(10);
        foodData.setSaturation(5.0F);

        foodData.tick();

        assertEquals(3.0F, foodData.getExhaustionLevel());
        assertEquals(10, foodData.getFoodLevel());
        assertEquals(5.0F, foodData.getSaturationLevel());
    }

    @Test
    void testTickDoesNothingWhenExhaustionAtThreshold() {
        foodData.setExhaustion(4.0F);
        foodData.setFoodLevel(10);
        foodData.setSaturation(5.0F);

        foodData.tick();

        assertEquals(4.0F, foodData.getExhaustionLevel());
        assertEquals(10, foodData.getFoodLevel());
        assertEquals(5.0F, foodData.getSaturationLevel());
    }

    @Test
    void testTickDrainsSaturationWhenExhaustionAboveThreshold() {
        foodData.setExhaustion(5.0F);
        foodData.setFoodLevel(10);
        foodData.setSaturation(5.0F);

        foodData.tick();

        assertEquals(1.0F, foodData.getExhaustionLevel());
        assertEquals(10, foodData.getFoodLevel());
        assertEquals(4.0F, foodData.getSaturationLevel());
    }

    @Test
    void testTickDrainsFoodLevelWhenSaturationIsZero() {
        foodData.setExhaustion(5.0F);
        foodData.setFoodLevel(10);
        foodData.setSaturation(0.0F);

        foodData.tick();

        assertEquals(1.0F, foodData.getExhaustionLevel());
        assertEquals(9, foodData.getFoodLevel());
        assertEquals(0.0F, foodData.getSaturationLevel());
    }

    @Test
    void testTickDoesNotDrainFoodLevelBelowZero() {
        foodData.setExhaustion(5.0F);
        foodData.setFoodLevel(0);
        foodData.setSaturation(0.0F);

        foodData.tick();

        assertEquals(1.0F, foodData.getExhaustionLevel());
        assertEquals(0, foodData.getFoodLevel());
        assertEquals(0.0F, foodData.getSaturationLevel());
    }

    @Test
    void testTickDoesNotDrainSaturationBelowZero() {
        foodData.setExhaustion(5.0F);
        foodData.setFoodLevel(10);
        foodData.setSaturation(0.5F);

        foodData.tick();

        assertEquals(1.0F, foodData.getExhaustionLevel());
        assertEquals(10, foodData.getFoodLevel());
        assertEquals(0.0F, foodData.getSaturationLevel());
    }

    @Test
    void testMultipleTicksDrainSaturationThenFood() {
        foodData.setExhaustion(10.0F);
        foodData.setFoodLevel(20);
        foodData.setSaturation(2.0F);

        foodData.tick();
        assertEquals(6.0F, foodData.getExhaustionLevel());
        assertEquals(20, foodData.getFoodLevel());
        assertEquals(1.0F, foodData.getSaturationLevel());

        foodData.tick();
        assertEquals(2.0F, foodData.getExhaustionLevel());
        assertEquals(20, foodData.getFoodLevel());
        assertEquals(0.0F, foodData.getSaturationLevel());

        foodData.setExhaustion(5.0F);
        foodData.tick();
        assertEquals(1.0F, foodData.getExhaustionLevel());
        assertEquals(19, foodData.getFoodLevel());
        assertEquals(0.0F, foodData.getSaturationLevel());
    }
}
