package org.sosly.villagetale.client;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.client.ZoneAdjustment.Target;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.shape.Cylinder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ZoneAdjustmentTest {
    private static final LevelHeightAccessor LEVEL = LevelHeightAccessor.create(-64, 384);
    private static final BlockPos BASE = new BlockPos(-12, 70, 4);
    private static final Vec3 CENTER = Vec3.atLowerCornerOf(BASE).add(0, 2, 0);

    @Test
    void boxScrollMovesOnlyTheHitFaceAndReversesInside() {
        AABB bounds = new AABB(-10, 3, -2, -7, 8, 6);
        for (Direction face : Direction.values()) {
            ZoneAdjustment adjustment = new ZoneAdjustment(new Box(bounds));
            Vec3 normal = Vec3.atLowerCornerOf(face.getNormal());
            Vec3 eye = bounds.getCenter().add(normal.scale(20));
            Target outside = adjustment.target(eye, normal.reverse());
            assertEquals(new Target(face, false), outside);
            adjustment.scroll(outside, -1, LEVEL);
            assertEquals(bounds.expandTowards(normal), adjustment.shape().getBounds());
            Target inside = adjustment.target(bounds.getCenter(), normal);
            assertEquals(new Target(face, true), inside);
            adjustment.scroll(inside, -1, LEVEL);
            assertEquals(bounds, adjustment.shape().getBounds());
            adjustment.scroll(outside, 100, LEVEL);
            AABB reduced = adjustment.shape().getBounds();
            assertEquals(1, reduced.max(face.getAxis()) - reduced.min(face.getAxis()));
            assertNull(adjustment.target(eye, normal));
        }
    }

    @Test
    void cylinderCapsResizeIndependentlyEvenWhenShrinkingPastOneBlock() {
        ZoneAdjustment adjustment = new ZoneAdjustment(new Cylinder(BASE, 3, 4));
        Vec3 up = new Vec3(0, 1, 0);
        Target bottom = adjustment.target(CENTER.add(0, -8, 0), up);
        assertEquals(new Target(Direction.DOWN, false), bottom);
        adjustment.scroll(bottom, -2, LEVEL);
        assertCylinder(adjustment, BASE.below(2), 3, 6);
        Target top = adjustment.target(CENTER, up);
        assertEquals(new Target(Direction.UP, true), top);
        adjustment.scroll(top, 1, LEVEL);
        assertCylinder(adjustment, BASE.below(2), 3, 7);
        adjustment.scroll(bottom, 20, LEVEL);
        assertCylinder(adjustment, BASE.above(4), 3, 1);
        Target above = adjustment.target(CENTER.add(0, 8, 0), up.reverse());
        assertEquals(new Target(Direction.UP, false), above);
        adjustment.scroll(above, 2, LEVEL);
        assertCylinder(adjustment, BASE.above(4), 3, 1);
    }

    @Test
    void cylinderSideUsesTheCircleInsteadOfItsBoundingBox() {
        ZoneAdjustment adjustment = new ZoneAdjustment(new Cylinder(BASE, 3, 4));
        Vec3 eye = CENTER.add(2.5, 0, 2.5);
        Vec3 west = new Vec3(-1, 0, 0);
        assertNull(adjustment.target(eye, new Vec3(0, 1, 0)));
        assertNull(adjustment.target(eye.add(0, 4, 0), west));
        assertNull(adjustment.target(eye, west.reverse()));
        Target side = adjustment.target(eye, west);
        assertEquals(new Target(Direction.SOUTH, false), side);
        adjustment.scroll(side, -1, LEVEL);
        assertCylinder(adjustment, BASE, 4, 4);
        Target inside = adjustment.target(CENTER, west);
        assertEquals(new Target(Direction.WEST, true), inside);
        adjustment.scroll(inside, -12, LEVEL);
        assertCylinder(adjustment, BASE, 1, 4);
    }

    @Test
    void obliqueRaysPickTheFirstSurfaceNotTheFarCap() {
        ZoneAdjustment adjustment = new ZoneAdjustment(new Cylinder(BASE, 3, 4));
        Vec3 diagonal = new Vec3(1, -1, 0).normalize();
        assertEquals(new Target(Direction.UP, false), adjustment.target(CENTER.add(-5, 6, 0), diagonal));
        assertEquals(new Target(Direction.WEST, false), adjustment.target(CENTER.add(-5, 3, 0), diagonal));
        assertEquals(new Target(Direction.DOWN, true), adjustment.target(CENTER, diagonal));
    }

    @Test
    void adjustmentCannotMoveCapsOutsideBuildHeight() {
        ZoneAdjustment adjustment = new ZoneAdjustment(new Cylinder(BASE, 2, 1));
        adjustment.scroll(new Target(Direction.UP, false), -500, LEVEL);
        adjustment.scroll(new Target(Direction.DOWN, false), -500, LEVEL);
        assertCylinder(adjustment, BASE.atY(-64), 2, 384);
    }

    private void assertCylinder(ZoneAdjustment adjustment, BlockPos base, int radius, int height) {
        Cylinder cylinder = (Cylinder) adjustment.shape();
        assertEquals(base, cylinder.getBaseCenter());
        assertEquals(radius, cylinder.getRadius());
        assertEquals(height, cylinder.getHeight());
    }
}
