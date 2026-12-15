package org.sosly.villagetale.command.villager;

import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.data.LivingEntityFoodData;
import org.sosly.villagetale.data.VillagerStats;
import org.sosly.villagetale.entity.Villager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VillagerServiceTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void debugExhaustionIgnoresEnduranceButStillCapsAtForty() {
        VillagerStats stats = new VillagerStats();
        stats.setEndurance(20);
        LivingEntityFoodData food = new LivingEntityFoodData(stats);
        Villager villager = mock(Villager.class);
        when(villager.getFoodData()).thenReturn(food);

        VillagerService.addExhaustion(villager, 10.0F);
        assertEquals(10.0F, food.getExhaustionLevel());

        food.setExhaustion(35.0F);
        VillagerService.addExhaustion(List.of(villager), 10.0F);
        assertEquals(40.0F, food.getExhaustionLevel());
    }
}
