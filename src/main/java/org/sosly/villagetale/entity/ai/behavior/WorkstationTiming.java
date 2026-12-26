package org.sosly.villagetale.entity.ai.behavior;

import org.sosly.villagetale.config.CommonConfig;

record WorkstationTiming(int handlingTicks, int reservationTicks, long lastWorkTick) {
    private static final int CLEANUP_TICKS = 1;
    private static final int START_TICK = 1;

    static WorkstationTiming start(long gameTime, int travelTicks, int actions, int intellect) {
        long duration = (long) actions * CommonConfig.itemHandlingDurationFor(intellect);
        int overhead = START_TICK + travelTicks + CLEANUP_TICKS;
        int handlingTicks = (int) Math.min(duration, Integer.MAX_VALUE - overhead);
        long lastWorkTick = gameTime + travelTicks + handlingTicks;
        return new WorkstationTiming(handlingTicks, overhead + handlingTicks, lastWorkTick);
    }

    boolean timedOut(long gameTime) {
        return gameTime > lastWorkTick;
    }
}
