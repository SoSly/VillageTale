package org.sosly.villagetale.data;

import net.minecraft.nbt.CompoundTag;

public class VillagerActivityTotals {
    private long itemsCarried;
    private long difficultyCompleted;
    private double hungerGained;

    public void record(VillagerActivity activity) {
        if (activity.type() != VillagerActivity.Type.BEHAVIOR_STOP) {
            return;
        }

        itemsCarried += positiveCount(activity.data().get(VillagerActivity.ITEMS_CARRIED));
        difficultyCompleted += positiveCount(activity.data().get(VillagerActivity.DIFFICULTY));
        if (activity.data().get(VillagerActivity.HUNGER_GAINED) instanceof Number number) {
            double hunger = number.doubleValue();
            if (Double.isFinite(hunger) && hunger > 0) {
                hungerGained += hunger;
            }
        }
    }

    private static long positiveCount(Object value) {
        return value instanceof Number number ? Math.max(0, number.longValue()) : 0;
    }

    public long getItemsCarried() {
        return itemsCarried;
    }

    public long getDifficultyCompleted() {
        return difficultyCompleted;
    }

    public double getHungerGained() {
        return hungerGained;
    }

    public void clear() {
        itemsCarried = 0;
        difficultyCompleted = 0;
        hungerGained = 0;
    }

    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("ItemsCarried", itemsCarried);
        tag.putLong("DifficultyCompleted", difficultyCompleted);
        tag.putDouble("HungerGained", hungerGained);
        return tag;
    }

    public void deserializeNBT(CompoundTag tag) {
        itemsCarried = tag.getLong("ItemsCarried");
        difficultyCompleted = tag.getLong("DifficultyCompleted");
        hungerGained = tag.getDouble("HungerGained");
    }
}
