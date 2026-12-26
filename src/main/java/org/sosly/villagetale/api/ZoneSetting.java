package org.sosly.villagetale.api;

import net.minecraft.resources.ResourceLocation;

public record ZoneSetting(ResourceLocation id, int minimum, int maximum, int defaultValue) {
    public boolean accepts(int value) {
        return value >= minimum && value <= maximum;
    }
}
