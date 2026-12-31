package org.sosly.villagetale.entity;

import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.schedule.Activity;
import org.sosly.villagetale.ModRegister;

public class Activities {
    public static final ModRegister<Activity> ACTIVITIES =
        new ModRegister<>(BuiltInRegistries.ACTIVITY);

    public static final Supplier<Activity> MORNING_IDLE =
        ACTIVITIES.register("morning_idle", () -> new Activity("morning_idle"));

    public static final Supplier<Activity> EVENING_IDLE =
        ACTIVITIES.register("evening_idle", () -> new Activity("evening_idle"));
}
