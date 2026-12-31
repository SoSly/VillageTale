package org.sosly.villagetale.zone.type;

import net.minecraft.resources.ResourceLocation;
import org.sosly.villagetale.VillageTale;

public class Foundry extends AbstractZoneType {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "foundry");

    @Override
    public ResourceLocation getID() {
        return ID;
    }
}
