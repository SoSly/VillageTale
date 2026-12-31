package org.sosly.villagetale.data;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.sosly.villagetale.data.VillagerStatProgression.Gain.ENDURANCE;
import static org.sosly.villagetale.data.VillagerStatProgression.Gain.INTELLECT;
import static org.sosly.villagetale.data.VillagerStatProgression.Gain.PHYSIQUE;

class VillagerStatProgressionTest {
    private static final long FIRST_NIGHT = 16000L;
    private static final long NEXT_NIGHT = 40000L;

    @Test
    void splitsOneRollBetweenTheThreeStatsAndNoGain() {
        assertRoll(0.10, PHYSIQUE, 3, 2, 2);
        assertRoll(0.17, INTELLECT, 2, 3, 2);
        assertRoll(0.30, ENDURANCE, 2, 2, 3);
        assertRoll(0.33, null, 2, 2, 2);
    }

    @Test
    void aGainIsGuaranteedAboveTheThresholdCapButTheSharesStayProportional() {
        VillagerStatProgression progression = new VillagerStatProgression();
        VillagerStats stats = new VillagerStats();
        recordWork(progression, 1200, 200, 0.0F);
        assertEquals(Optional.of(PHYSIQUE), progression.evaluate(FIRST_NIGHT, stats, randomAt(0.749)));

        stats = new VillagerStats();
        recordWork(progression, 1200, 200, 0.0F);
        assertEquals(Optional.of(INTELLECT), progression.evaluate(NEXT_NIGHT, stats, randomAt(0.75)));
    }

    @Test
    void higherStatsReduceTheChanceAndCappedStatsCannotGain() {
        VillagerStatProgression progression = new VillagerStatProgression();
        VillagerStats stats = new VillagerStats();
        recordWork(progression, 80, 0, 0.0F);
        assertEquals(Optional.of(PHYSIQUE), progression.evaluate(FIRST_NIGHT, stats, randomAt(0.075)));

        stats.setPhysique(10);
        recordWork(progression, 80, 0, 0.0F);
        assertTrue(progression.evaluate(NEXT_NIGHT, stats, randomAt(0.075)).isEmpty());
        assertEquals(10, stats.getPhysique());

        stats.setPhysique(20);
        recordWork(progression, 10_000, 0, 0.0F);
        assertTrue(progression.evaluate(64000L, stats, randomAt(0.0)).isEmpty());
        assertEquals(20, stats.getPhysique());
    }

    @Test
    void fractionalChancesWorkAndZeroActivityNeverGains() {
        VillagerStatProgression progression = new VillagerStatProgression();
        VillagerStats stats = new VillagerStats();
        recordWork(progression, 0, 0, 0.5F);
        assertEquals(Optional.of(ENDURANCE), progression.evaluate(FIRST_NIGHT, stats, randomAt(0.002)));

        recordWork(progression, 0, 0, 0.5F);
        assertTrue(progression.evaluate(NEXT_NIGHT, stats, randomAt(0.0025)).isEmpty());
        assertTrue(progression.evaluate(64000L, stats, randomAt(0.0)).isEmpty());
    }

    @Test
    void aFailedRollStillConsumesTheNightAndSurvivesReload() {
        VillagerStatProgression progression = new VillagerStatProgression();
        VillagerStats stats = new VillagerStats();
        RandomSource random = mock(RandomSource.class);
        when(random.nextDouble()).thenReturn(0.99, 0.0);
        recordWork(progression, 1, 1, 0.5F);
        assertTrue(progression.evaluate(FIRST_NIGHT, stats, random).isEmpty());
        assertTotalsCleared(progression);

        recordWork(progression, 0, 0, 1.5F);
        assertTrue(progression.evaluate(18000L, stats, random).isEmpty());
        VillagerStatProgression reloaded = new VillagerStatProgression();
        reloaded.deserializeNBT(progression.serializeNBT());
        assertTrue(reloaded.evaluate(23000L, stats, random).isEmpty());
        assertEquals(1.5, reloaded.getActivityTotals().getHungerGained());
        verify(random).nextDouble();

        assertEquals(Optional.of(ENDURANCE), reloaded.evaluate(NEXT_NIGHT, stats, random));
        assertEquals(2, stats.getEndurance());
        assertTotalsCleared(reloaded);
        verify(random, times(2)).nextDouble();
    }

    private static void assertRoll(double roll, VillagerStatProgression.Gain gain, int physique, int intellect, int endurance) {
        VillagerStatProgression progression = new VillagerStatProgression();
        VillagerStats stats = new VillagerStats();
        stats.setPhysique(2);
        stats.setIntellect(2);
        stats.setEndurance(2);
        recordWork(progression, 128, 40, 20.0F);

        RandomSource random = randomAt(roll);
        assertEquals(Optional.ofNullable(gain), progression.evaluate(FIRST_NIGHT, stats, random));
        assertEquals(physique, stats.getPhysique());
        assertEquals(intellect, stats.getIntellect());
        assertEquals(endurance, stats.getEndurance());
        assertTotalsCleared(progression);
        verify(random).nextDouble();
    }

    private static void recordWork(VillagerStatProgression progression, int items, int difficulty, float hunger) {
        progression.getActivityTotals().record(new VillagerActivity(VillagerActivity.Type.BEHAVIOR_STOP, 0L,
                ResourceLocation.fromNamespaceAndPath("villagetale", "test"), UUID.randomUUID(), Map.of(VillagerActivity.ITEMS_CARRIED,
                items, VillagerActivity.DIFFICULTY, difficulty, VillagerActivity.HUNGER_GAINED, hunger)));
    }

    private static void assertTotalsCleared(VillagerStatProgression progression) {
        assertEquals(0L, progression.getActivityTotals().getItemsCarried());
        assertEquals(0L, progression.getActivityTotals().getDifficultyCompleted());
        assertEquals(0.0, progression.getActivityTotals().getHungerGained());
    }

    private static RandomSource randomAt(double roll) {
        RandomSource random = mock(RandomSource.class);
        when(random.nextDouble()).thenReturn(roll);
        return random;
    }
}
