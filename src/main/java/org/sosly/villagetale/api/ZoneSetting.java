package org.sosly.villagetale.api;

import net.minecraft.resources.ResourceLocation;
import org.sosly.villagetale.VillageTale;

public record ZoneSetting(ResourceLocation id, int minimum, int maximum, int defaultValue) {
    public static final ZoneSetting DEPOSIT_LOCALLY = new ZoneSetting(ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "deposit_locally"), 0, 1, 0);

    public boolean accepts(int value) {
        return value >= minimum && value <= maximum;
    }
}
