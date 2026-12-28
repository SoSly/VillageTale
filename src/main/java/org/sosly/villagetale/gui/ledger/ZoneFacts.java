package org.sosly.villagetale.gui.ledger;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.shape.Cylinder;
import org.sosly.villagetale.zone.shape.Point;
import org.sosly.villagetale.zone.shape.Route;

import static org.sosly.villagetale.gui.ledger.LedgerSheet.tr;

final class ZoneFacts {
    record Fact(String label, String value) {}

    private ZoneFacts() {}

    static List<Fact> boundaries(IZoneShape shape) {
        List<Fact> rows = new ArrayList<>();
        rows.add(new Fact(tr("shape"), MayorsLedgerScreen.shape(shape)));
        if (shape instanceof Box box) {
            AABB bounds = box.getBounds();
            rows.add(new Fact(tr("first_corner"), BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ).toShortString()));
            rows.add(new Fact(tr("second_corner"), BlockPos.containing(bounds.maxX - 1, bounds.maxY - 1, bounds.maxZ - 1).toShortString()));
        } else if (shape instanceof Cylinder cylinder) {
            rows.add(new Fact(tr("center"), cylinder.getBaseCenter().toShortString()));
            rows.add(new Fact(tr("radius"), Integer.toString(cylinder.getRadius())));
            rows.add(new Fact(tr("height"), Integer.toString(cylinder.getHeight())));
        } else if (shape instanceof Point point) {
            rows.add(new Fact(tr("position"), point.getPos().toShortString()));
        } else if (shape instanceof Route route) {
            List<BlockPos> points = route.getPath();
            if (!points.isEmpty()) {
                rows.add(new Fact(tr("start"), points.get(0).toShortString()));
                rows.add(new Fact(tr("end"), points.get(points.size() - 1).toShortString()));
            }
        }
        rows.add(new Fact(tr("area"), tr("blocks", shape.getHorizontalArea())));
        return rows;
    }
}
