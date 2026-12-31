package org.sosly.villagetale.event;

import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import org.sosly.villagetale.api.IZoneType;
import org.sosly.villagetale.zone.ZoneRegistry;

public class RegisterZoneTypesEvent {
    private final ZoneRegistry registry;

    public RegisterZoneTypesEvent(ZoneRegistry zoneTypes) {
        this.registry = zoneTypes;
    }

    public void register(ResourceLocation id, Supplier<IZoneType> factory) {
        registry.register(id, factory);
    }

    public void register(ResourceLocation id, IZoneType type) {
        registry.register(id, type);
    }
}
