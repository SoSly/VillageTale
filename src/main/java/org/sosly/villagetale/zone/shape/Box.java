package org.sosly.villagetale.zone.shape;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.api.IZoneType;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.network.packets.clientbound.ZoneBoundary;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.ZoneRegistry;

public class Box implements IZoneShape {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "box");


    private AABB bounds;

    public Box() {
    }

    public Box(AABB bounds) {
        this.bounds = bounds;
    }

    @Override
    public AABB getBounds() {
        return bounds;
    }

    @Override
    public int getHorizontalArea() {
        return (int) (bounds.getXsize() * bounds.getZsize());
    }

    @Override
    public boolean containsPosition(BlockPos pos) {
        return bounds.contains(pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    public boolean containsPosition(BlockPos pos, int buffer) {
        return bounds.inflate(buffer, 0, buffer).contains(pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    public ResourceLocation getID() {
        return ID;
    }

    @Override
    public List<BlockPos> getPOIs(Predicate<BlockPos> isPOI) {
        return BlockPos.betweenClosedStream(
                Mth.floor(bounds.minX), Mth.floor(bounds.minY), Mth.floor(bounds.minZ),
                Mth.ceil(bounds.maxX) - 1, Mth.ceil(bounds.maxY) - 1, Mth.ceil(bounds.maxZ) - 1)
                .filter(pos -> isPOI.test(pos))
                .map(BlockPos::immutable)
                .toList();
    }

    @Override
    public BlockPos getStartPosition() {
        Vec3 center = bounds.getCenter();
        BlockPos centerPos = BlockPos.containing(center);
        return new BlockPos(centerPos.getX(), (int) bounds.minY, centerPos.getZ());
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        BlockPos min = new BlockPos((int) bounds.minX, (int) bounds.minY, (int) bounds.minZ);
        BlockPos max = new BlockPos((int) bounds.maxX, (int) bounds.maxY, (int) bounds.maxZ);
        tag.putLong("min", min.asLong());
        tag.putLong("max", max.asLong());
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        BlockPos min = BlockPos.of(tag.getLong("min"));
        BlockPos max = BlockPos.of(tag.getLong("max"));
        bounds = new AABB(Vec3.atLowerCornerOf(min), Vec3.atLowerCornerOf(max));
    }

    @Override
    public ZoneBoundary createBoundaryPacket(UUID zoneId, UUID villageId) {
        return new ZoneBoundary(zoneId, villageId, getID(), bounds);
    }

    public static Builder builder(Level level, IVillageCapability village, int ordinal) {
        return new Builder(level, village, ordinal);
    }

    public static class Builder {
        private final Level level;
        private final IVillageCapability village;
        private final int ordinal;
        private AABB bounds;

        private IZoneType type;

        private Builder(Level level, IVillageCapability village, int ordinal) {
            this.level = level;
            this.village = village;
            this.ordinal = ordinal;
        }

        public Builder setBounds(AABB bounds) {
            this.bounds = bounds;
            return this;
        }

        public Builder setType(ResourceLocation type) {
            this.type = ZoneRegistry.INSTANCE.type(type);
            return this;
        }

        public Zone build() {
            if (type == null) {
                throw new IllegalStateException("Zone has no type");
            }

            if (bounds == null) {
                throw new IllegalStateException("Box Zone has no bounds");
            }

            return new Zone(level, UUID.randomUUID(), village, ordinal, new Box(bounds), type);
        }
    }
}
