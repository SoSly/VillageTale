package org.sosly.villagetale.data;

import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.RandomSource;
import org.sosly.villagetale.config.CommonConfig;

public class VillagerStatProgression {
    private static final int TICKS_PER_DAY = 24000;
    private static final long NO_NIGHT_EVALUATED = Long.MIN_VALUE;

    private final VillagerActivityTotals activityTotals = new VillagerActivityTotals();
    private long lastEvaluatedNight = NO_NIGHT_EVALUATED;

    public enum Gain {
        PHYSIQUE,
        INTELLECT,
        ENDURANCE
    }

    public VillagerActivityTotals getActivityTotals() {
        return activityTotals;
    }

    public Optional<Gain> evaluate(long dayTime, VillagerStats stats, RandomSource random) {
        long night = Math.floorDiv(dayTime, TICKS_PER_DAY);
        if (night == lastEvaluatedNight) {
            return Optional.empty();
        }

        lastEvaluatedNight = night;
        Optional<Gain> gain = rollForGain(stats, random.nextDouble() * 100);
        activityTotals.clear();
        return gain;
    }

    private Optional<Gain> rollForGain(VillagerStats stats, double roll) {
        double physique = adjustedWeight(activityTotals.getItemsCarried(), CommonConfig.physiqueGainWeight, stats.getPhysique());
        double intellect = adjustedWeight(activityTotals.getDifficultyCompleted(), CommonConfig.intellectGainWeight, stats.getIntellect());
        double endurance = adjustedWeight(activityTotals.getHungerGained(), CommonConfig.enduranceGainWeight, stats.getEndurance());
        double total = physique + intellect + endurance;
        double threshold = Math.min(100, total / CommonConfig.statGainDifficulty);
        if (roll >= threshold) {
            return Optional.empty();
        }

        if (roll < threshold * (physique / total)) {
            stats.setPhysique(stats.getPhysique() + 1);
            return Optional.of(Gain.PHYSIQUE);
        }
        if (roll < threshold * ((physique + intellect) / total)) {
            stats.setIntellect(stats.getIntellect() + 1);
            return Optional.of(Gain.INTELLECT);
        }

        stats.setEndurance(stats.getEndurance() + 1);
        return Optional.of(Gain.ENDURANCE);
    }

    private static double adjustedWeight(double activity, double gainWeight, int stat) {
        return activity * gainWeight * (100 - stat * 5) / 100;
    }

    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.put("ActivityTotals", activityTotals.serializeNBT());
        if (lastEvaluatedNight != NO_NIGHT_EVALUATED) {
            tag.putLong("LastEvaluatedNight", lastEvaluatedNight);
        }
        return tag;
    }

    public void deserializeNBT(CompoundTag tag) {
        activityTotals.deserializeNBT(tag.getCompound("ActivityTotals"));
        lastEvaluatedNight = tag.contains("LastEvaluatedNight", Tag.TAG_LONG)
                ? tag.getLong("LastEvaluatedNight") : NO_NIGHT_EVALUATED;
    }
}
