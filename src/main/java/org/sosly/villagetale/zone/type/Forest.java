package org.sosly.villagetale.zone.type;

import net.minecraft.resources.ResourceLocation;
import org.sosly.villagetale.VillageTale;

public class Forest extends AbstractZoneType {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "forest");

    @Override
    public ResourceLocation getID() {
        return ID;
    }
}
