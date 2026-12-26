package org.sosly.villagetale.entity.ai.sensor;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.data.LivingEntityFoodData;
import org.sosly.villagetale.data.VillagerStats;
import org.sosly.villagetale.entity.Villager;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HasFoodTest {
    private final Villager villager = mock(Villager.class);
    private final LivingEntityFoodData food = new LivingEntityFoodData(new VillagerStats());

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void setUp() {
        when(villager.getFoodData()).thenReturn(food);
        when(villager.getMaxHealth()).thenReturn(20.0F);
        when(villager.getHealth()).thenReturn(17.0F);
    }

    @Test
    void injuryCreatesFoodDemandBeforeTheHungerThreshold() {
        food.setFoodLevel(14);
        assertTrue(HasFood.needsFoodForRecovery(villager));

        when(villager.getHealth()).thenReturn(20.0F);
        assertFalse(HasFood.needsFoodForRecovery(villager));
    }

    @Test
    void injuryCreatesFoodDemandEvenAboveTheEatingThresholdUntilFull() {
        food.setFoodLevel(18);
        assertTrue(HasFood.needsFoodForRecovery(villager));
        food.setFoodLevel(19);
        assertTrue(HasFood.needsFoodForRecovery(villager));
        food.setFoodLevel(20);
        assertFalse(HasFood.needsFoodForRecovery(villager));
    }
}
