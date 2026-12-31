package org.sosly.villagetale.zone.type;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.api.ZoneSetting;

public class MineEntrance extends AbstractZoneType {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "mine_entrance");
    public static final ResourceLocation Y_LEVEL = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "y_level");
    public static final ResourceLocation WOOD = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "wood_species");
    public static final ResourceLocation DIRECTION = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "stair_direction");
    public static final List<Direction> DIRECTIONS = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);
    public static final List<String> WOODS = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak",
            "mangrove", "cherry", "bamboo", "crimson", "warped");
    private int minimumY;
    private int maximumY;
    private boolean locked;

    @Override
    public ResourceLocation getID() {
        return ID;
    }

    @Override
    public void initialize(Level level, IZoneShape shape) {
        minimumY = level.getMinBuildHeight();
        maximumY = level.getMaxBuildHeight() - 1;
    }

    @Override
    public List<ZoneSetting> getSettings(IZoneShape shape) {
        return List.of(new ZoneSetting(Y_LEVEL, minimumY, maximumY, Mth.clamp(-53, minimumY, maximumY)),
                new ZoneSetting(WOOD, 0, WOODS.size() - 1, 0), new ZoneSetting(DIRECTION, 0, DIRECTIONS.size() - 1, 0));
    }

    public static Component label(ResourceLocation key, int value) {
        if (WOOD.equals(key)) {
            return Component.translatable("villagetale.wood." + WOODS.get(value));
        }
        if (DIRECTION.equals(key)) {
            return Component.translatable("villagetale.direction." + DIRECTIONS.get(value).getName());
        }
        return Component.literal(Integer.toString(value));
    }

    public boolean isLocked() {
        return locked;
    }

    public void lock() {
        locked = true;
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("minY", minimumY);
        tag.putInt("maxY", maximumY);
        tag.putBoolean("locked", locked);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        minimumY = tag.getInt("minY");
        maximumY = tag.getInt("maxY");
        locked = tag.getBoolean("locked");
    }
}
