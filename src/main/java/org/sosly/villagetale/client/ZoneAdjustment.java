package org.sosly.villagetale.client;

import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.shape.Cylinder;

public final class ZoneAdjustment {
    private IZoneShape shape;

    ZoneAdjustment(IZoneShape shape) {
        this.shape = shape;
    }

    public IZoneShape shape() {
        return shape;
    }

    public Target target(Camera camera) {
        return target(camera.getPosition(), new Vec3(camera.getLookVector()));
    }

    Target target(Vec3 eye, Vec3 look) {
        if (shape instanceof Cylinder cylinder) {
            return targetCylinder(cylinder, eye.subtract(Vec3.atLowerCornerOf(cylinder.getBaseCenter())), look);
        }
        AABB bounds = shape.getBounds();
        boolean inside = bounds.contains(eye);
        double reach = eye.distanceTo(bounds.getCenter()) + bounds.getXsize() + bounds.getYsize() + bounds.getZsize();
        Vec3 end = eye.add(look.scale(reach));
        // Vanilla clips entry faces only. Trace back toward the camera to find the exit face from inside.
        BlockHitResult hit = AABB.clip(List.of(bounds), inside ? end : eye, inside ? eye : end, BlockPos.ZERO);
        return hit == null ? null : new Target(hit.getDirection(), inside);
    }

    private Target targetCylinder(Cylinder cylinder, Vec3 eye, Vec3 look) {
        double radiusSquared = (double) cylinder.getRadius() * cylinder.getRadius();
        int height = cylinder.getHeight();
        boolean inside = eye.horizontalDistanceSqr() <= radiusSquared && eye.y >= 0 && eye.y < height;
        if (look.y != 0) {
            boolean top = (look.y > 0) == inside;
            double distance = ((top ? height : 0) - eye.y) / look.y;
            if (distance >= 0 && eye.add(look.scale(distance)).horizontalDistanceSqr() <= radiusSquared) {
                return new Target(top ? Direction.UP : Direction.DOWN, inside);
            }
        }

        // Intersect the horizontal ray with the circle, then reject hits beyond either cap.
        double a = look.horizontalDistanceSqr();
        double halfB = eye.x * look.x + eye.z * look.z;
        double discriminant = halfB * halfB - a * (eye.horizontalDistanceSqr() - radiusSquared);
        if (a == 0 || discriminant < 0) {
            return null;
        }
        double distance = (-halfB + (inside ? 1 : -1) * Math.sqrt(discriminant)) / a;
        Vec3 hit = eye.add(look.scale(distance));
        if (distance < 0 || hit.y < 0 || hit.y > height) {
            return null;
        }
        return new Target(Direction.getNearest(hit.x, 0, hit.z), inside);
    }

    void scroll(Target target, double delta, LevelHeightAccessor level) {
        if (target == null || delta == 0) {
            return;
        }
        int steps = (int) Math.copySign(Math.ceil(Math.abs(delta)), delta);
        int change = target.inside() ? steps : -steps;
        Direction face = target.face();
        AABB bounds = shape.getBounds();
        if (face == Direction.UP) {
            change = Math.min(change, level.getMaxBuildHeight() - (int) bounds.maxY);
        } else if (face == Direction.DOWN) {
            change = Math.min(change, (int) bounds.minY - level.getMinBuildHeight());
        }
        if (shape instanceof Cylinder cylinder) {
            shape = resizeCylinder(cylinder, face, change);
            return;
        }
        AABB resized = switch (face) {
            case WEST -> bounds.setMinX(Math.min(bounds.minX - change, bounds.maxX - 1));
            case EAST -> bounds.setMaxX(Math.max(bounds.maxX + change, bounds.minX + 1));
            case DOWN -> bounds.setMinY(Math.min(bounds.minY - change, bounds.maxY - 1));
            case UP -> bounds.setMaxY(Math.max(bounds.maxY + change, bounds.minY + 1));
            case NORTH -> bounds.setMinZ(Math.min(bounds.minZ - change, bounds.maxZ - 1));
            case SOUTH -> bounds.setMaxZ(Math.max(bounds.maxZ + change, bounds.minZ + 1));
        };
        shape = new Box(resized);
    }

    private Cylinder resizeCylinder(Cylinder cylinder, Direction face, int change) {
        BlockPos center = cylinder.getBaseCenter();
        int radius = cylinder.getRadius();
        int height = cylinder.getHeight();
        if (face.getAxis().isHorizontal()) {
            return new Cylinder(center, Math.max(1, radius + change), height);
        }
        int newHeight = Math.max(1, height + change);
        if (face == Direction.DOWN) {
            center = center.above(height - newHeight);
        }
        return new Cylinder(center, radius, newHeight);
    }

    public record Target(Direction face, boolean inside) {}
}
