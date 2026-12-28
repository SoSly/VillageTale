package org.sosly.villagetale.client;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.helper.LedgerSession.Mode;
import org.sosly.villagetale.network.packets.serverbound.SetLedgerMode;
import org.sosly.villagetale.zone.shape.Box;
import org.sosly.villagetale.zone.shape.Cylinder;
import org.sosly.villagetale.zone.shape.Point;
import org.sosly.villagetale.zone.shape.Route;

@OnlyIn(Dist.CLIENT)
public class ZoneCreationManager {
    private static ZoneCreationManager instance;

    private CreationMode mode = CreationMode.INACTIVE;
    private UUID villageId;
    private BlockPos startPos;
    private ZoneAdjustment adjustment;
    private IZoneShape reference;
    private final List<BlockPos> routeWaypoints = new ArrayList<>();
    private Consumer<IZoneShape> selected;

    private ZoneCreationManager() {
    }

    public static ZoneCreationManager getInstance() {
        if (instance == null) {
            instance = new ZoneCreationManager();
        }
        return instance;
    }

    public void start(UUID villageId, CreationMode mode, Consumer<IZoneShape> selected) {
        this.mode = mode;
        this.selected = selected;
        this.villageId = villageId;
        this.startPos = null;
        this.adjustment = null;
        this.reference = null;
        this.routeWaypoints.clear();
        sendMode(Mode.SURVEYING);
    }

    public void replan(UUID villageId, IZoneShape original, Consumer<IZoneShape> selected) {
        if (original instanceof Box || original instanceof Cylinder) {
            start(villageId, CreationMode.ADJUSTING, selected);
            adjustment = new ZoneAdjustment(original);
            return;
        }
        start(villageId, original instanceof Point ? CreationMode.POINT : CreationMode.ROUTE_WAYPOINTS, selected);
        reference = original;
    }

    public boolean handleClick(BlockPos pos) {
        switch (mode) {
            case BOX_FIRST_CORNER, CYLINDER_CENTER -> {
                startPos = pos;
                mode = mode == CreationMode.BOX_FIRST_CORNER ? CreationMode.BOX_SECOND_CORNER : CreationMode.CYLINDER_DIMENSIONS;
            }
            case BOX_SECOND_CORNER, CYLINDER_DIMENSIONS -> {
                adjustment = new ZoneAdjustment(preview(pos));
                mode = CreationMode.ADJUSTING;
            }
            case POINT -> finish(new Point(pos));
            case ROUTE_WAYPOINTS -> handleRouteClick(pos);
            case ADJUSTING -> confirm();
            default -> {
                return false;
            }
        }
        return true;
    }

    private void handleRouteClick(BlockPos pos) {
        if (routeWaypoints.isEmpty() || !pos.equals(routeWaypoints.get(routeWaypoints.size() - 1))) {
            routeWaypoints.add(pos);
            return;
        }
        Route route = new Route();
        routeWaypoints.forEach(route::addPoint);
        finish(route);
    }

    void confirm() {
        finish(adjustment.shape());
    }

    private void finish(IZoneShape shape) {
        Consumer<IZoneShape> callback = selected;
        reset(Mode.BROWSING);
        callback.accept(shape);
    }

    public void cancel() {
        if (isActive()) {
            reset(Mode.CLOSED);
        }
    }

    private void reset(Mode next) {
        this.selected = null;
        this.mode = CreationMode.INACTIVE;
        this.villageId = null;
        this.startPos = null;
        this.adjustment = null;
        this.reference = null;
        this.routeWaypoints.clear();
        sendMode(next);
    }

    private void sendMode(Mode next) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getConnection() != null) {
            SetLedgerMode.send(next);
        }
    }

    public UUID getVillageId() {
        return villageId;
    }

    public boolean isActive() {
        return mode != CreationMode.INACTIVE;
    }

    public CreationMode getMode() {
        return mode;
    }

    public ZoneAdjustment getAdjustment() {
        return adjustment;
    }

    public IZoneShape getReference() {
        return reference;
    }

    public IZoneShape getPreviewShape(Vec3 cursorPos) {
        if (adjustment != null) {
            return adjustment.shape();
        }
        return cursorPos == null ? null : preview(BlockPos.containing(cursorPos));
    }

    private IZoneShape preview(BlockPos cursor) {
        return switch (mode) {
            case BOX_SECOND_CORNER -> new Box(new AABB(startPos, cursor).expandTowards(1, 1, 1));
            case POINT -> new Point(cursor);
            case CYLINDER_DIMENSIONS -> getCylinderPreview(cursor);
            case ROUTE_WAYPOINTS -> getRoutePreview(cursor);
            default -> null;
        };
    }

    private Cylinder getCylinderPreview(BlockPos cursor) {
        double dx = cursor.getX() - startPos.getX();
        double dz = cursor.getZ() - startPos.getZ();
        int radius = Math.max(1, (int) Math.ceil(Math.sqrt(dx * dx + dz * dz)));
        int height = Math.abs(cursor.getY() - startPos.getY()) + 1;
        int minY = Math.min(startPos.getY(), cursor.getY());
        BlockPos baseCenter = new BlockPos(startPos.getX(), minY, startPos.getZ());
        return new Cylinder(baseCenter, radius, height);
    }

    private Route getRoutePreview(BlockPos cursor) {
        Route route = new Route();
        routeWaypoints.forEach(route::addPoint);
        route.addPoint(cursor);
        return route;
    }

    public enum CreationMode {
        INACTIVE,
        BOX_FIRST_CORNER,
        BOX_SECOND_CORNER,
        POINT,
        CYLINDER_CENTER,
        CYLINDER_DIMENSIONS,
        ADJUSTING,
        ROUTE_WAYPOINTS
    }
}
