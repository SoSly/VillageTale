package org.sosly.villagetale.zone.type;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.api.ZoneSetting;

public class Pen extends AbstractZoneType {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "pen");

    public static final ResourceLocation BREEDING_LIMIT = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "breeding_limit");
    public static final ResourceLocation CULLING_LIMIT = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "culling_limit");

    @Override
    public List<ZoneSetting> getSettings(IZoneShape shape) {
        int area = shape.getHorizontalArea();
        if (area < 1) {
            return List.of();
        }
        return List.of(new ZoneSetting(BREEDING_LIMIT, 1, area, area), new ZoneSetting(CULLING_LIMIT, 1, area, area));
    }

    @Override
    public ResourceLocation getID() {
        return ID;
    }
}
