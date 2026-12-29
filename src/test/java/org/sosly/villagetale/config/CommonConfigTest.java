package org.sosly.villagetale.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommonConfigTest {
    private static final ForgeConfigSpec SPEC = CommonConfig.build();
    private static final List<String> MULTIPLIER_PATH = List.of("Village Tale Config", "Villager Settings", "enduranceExhaustionMultiplier");
    private static final List<String> RATE_PATH = List.of("Village Tale Config", "Villager Settings", "enduranceReductionRate");

    @AfterEach
    void restoreDefaults() {
        load(1.0, 0.03);
        SPEC.setConfig(null);
    }

    @Test
    void productionStockIntervalDefaultsToTwoHundredTicksAndCanBeChanged() {
        CommentedConfig config = CommentedConfig.inMemory();
        SPEC.correct(config);
        config.set(List.of("Village Tale Config", "General Village Settings", "productionStockRefreshInterval"), 50);
        SPEC.setConfig(config);
        CommonConfig.onLoad(null);
        assertEquals(50, CommonConfig.productionStockRefreshInterval);
        load(1.0, 0.03);
        assertEquals(200, CommonConfig.productionStockRefreshInterval);
    }

    @Test
    void loadsCraftingMultipliersAndRestoresDefaults() {
        CommentedConfig config = CommentedConfig.inMemory();
        SPEC.correct(config);
        config.set(List.of("Village Tale Config", "Villager Settings", "uniqueMultiplier"), 6);
        config.set(List.of("Village Tale Config", "Villager Settings", "intellectMultiplier"), 1.25);
        SPEC.setConfig(config);
        CommonConfig.onLoad(null);
        assertEquals(6, CommonConfig.uniqueMultiplier);
        assertEquals(1.25, CommonConfig.intellectMultiplier);

        load(1.0, 0.03);
        assertEquals(10, CommonConfig.uniqueMultiplier);
        assertEquals(2.5, CommonConfig.intellectMultiplier);
    }

    @Test
    void scalesHandlingTimeWithConfiguredIntellectRateAndClampsEachAction() {
        CommentedConfig config = CommentedConfig.inMemory();
        SPEC.correct(config);
        config.set(List.of("Village Tale Config", "Villager Settings", "baseItemHandlingDuration"), 30);
        config.set(List.of("Village Tale Config", "Villager Settings", "intellectSpeedRate"), 2);
        SPEC.setConfig(config);
        CommonConfig.onLoad(null);
        assertEquals(10, CommonConfig.itemHandlingDurationFor(10));
        assertEquals(5, CommonConfig.itemHandlingDurationFor(20));

        load(1.0, 0.03);
        assertEquals(39, CommonConfig.itemHandlingDurationFor(1));
        assertEquals(20, CommonConfig.itemHandlingDurationFor(20));
    }

    @Test
    void scalesBreakIntervalsWithDiminishingReturnsAndReloadsAllFourSettings() {
        load(1.0, 0.03);
        assertEquals(600.0, CommonConfig.breakIntervalFor(1));
        assertEquals(2364.0, CommonConfig.breakIntervalFor(5), 0.0001);
        assertEquals(300, CommonConfig.breakDuration);
        double previousGain = Double.MAX_VALUE;
        for (int endurance = 2; endurance <= 20; endurance++) {
            double gain = CommonConfig.breakIntervalFor(endurance) - CommonConfig.breakIntervalFor(endurance - 1);
            assertTrue(gain > 0 && gain < previousGain);
            previousGain = gain;
        }

        CommentedConfig config = CommentedConfig.inMemory();
        SPEC.correct(config);
        config.set(List.of("Village Tale Config", "Villager Settings", "baseBreakInterval"), 100);
        config.set(List.of("Village Tale Config", "Villager Settings", "breakBaseMultiplier"), 1.5);
        config.set(List.of("Village Tale Config", "Villager Settings", "breakScalingFactor"), 0.25);
        config.set(List.of("Village Tale Config", "Villager Settings", "breakDuration"), 17);
        SPEC.setConfig(config);
        CommonConfig.onLoad(null);
        assertEquals(200.0, CommonConfig.breakIntervalFor(5));
        assertEquals(17, CommonConfig.breakDuration);
    }

    @Test
    void keepsDefaultsWhenTheFirstPairIsInvalid() {
        load(0.5, 0.03);
        assertEquals(0.97, CommonConfig.exhaustionMultiplierFor(1));
        assertEquals(0.4, CommonConfig.exhaustionMultiplierFor(20));
    }

    @Test
    void reloadKeepsTheEntireLastValidPairUntilBothValuesAreValid() {
        load(2, 0.05);
        assertEquals(1.95, CommonConfig.exhaustionMultiplierFor(1));
        assertEquals(1.0, CommonConfig.exhaustionMultiplierFor(20));

        load(3.0, 0.25);
        load(Double.NaN, 0.05);
        load(3.0, Double.POSITIVE_INFINITY);
        load(-1.0, 0.0);
        load(3.0, -0.1);
        load("three", 0.0);
        assertEquals(1.95, CommonConfig.exhaustionMultiplierFor(1));
        assertEquals(1.0, CommonConfig.exhaustionMultiplierFor(20));

        load(0.5, 0.025);
        assertEquals(0.475, CommonConfig.exhaustionMultiplierFor(1));
        assertEquals(0.0, CommonConfig.exhaustionMultiplierFor(20));
    }

    private static void load(Object multiplier, Object rate) {
        CommentedConfig config = CommentedConfig.inMemory();
        SPEC.correct(config);
        config.set(MULTIPLIER_PATH, multiplier);
        config.set(RATE_PATH, rate);
        SPEC.setConfig(config);
        CommonConfig.onLoad(null);
    }
}
