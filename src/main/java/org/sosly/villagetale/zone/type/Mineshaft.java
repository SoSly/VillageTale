package org.sosly.villagetale.zone.type;

import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.mine.MineLayout;

public class Mineshaft extends AbstractZoneType {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "mineshaft");
    public static final ResourceLocation STANDARD = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "mineshaft/chambers/standard");
    private ResourceLocation structure = STANDARD;
    private UUID entrance;
    private UUID parent;
    private int sequence;
    private Direction travel;
    private boolean descending;
    private Direction exit;
    private boolean complete;
    private MineLayout layout;

    public Mineshaft() {}

    public Mineshaft(UUID entrance, UUID parent, int sequence, Direction travel, boolean descending) {
        this.entrance = entrance;
        this.parent = parent;
        this.sequence = sequence;
        this.travel = travel;
        this.descending = descending;
    }

    @Override
    public ResourceLocation getID() {
        return ID;
    }

    public ResourceLocation structure() {
        return structure;
    }

    public UUID entrance() {
        return entrance;
    }

    public UUID parent() {
        return parent;
    }

    public int sequence() {
        return sequence;
    }

    public Direction travel() {
        return travel;
    }

    public boolean descending() {
        return descending;
    }

    public Direction exit() {
        return exit;
    }

    public MineLayout layout() {
        return layout;
    }

    public void setLayout(MineLayout layout) {
        this.layout = layout;
    }

    public void descend(Direction direction) {
        exit = direction;
        layout = null;
    }

    public boolean complete() {
        return complete;
    }

    public void finish() {
        complete = true;
        layout = null;
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putString("structure", structure.toString());
        tag.putUUID("entrance", entrance);
        tag.putUUID("parent", parent);
        tag.putInt("sequence", sequence);
        tag.putString("travel", travel.getName());
        tag.putBoolean("descending", descending);
        if (exit != null) {
            tag.putString("exit", exit.getName());
        }
        tag.putBoolean("complete", complete);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        structure = ResourceLocation.parse(tag.getString("structure"));
        entrance = tag.getUUID("entrance");
        parent = tag.getUUID("parent");
        sequence = tag.getInt("sequence");
        travel = Direction.byName(tag.getString("travel"));
        descending = tag.getBoolean("descending");
        exit = Direction.byName(tag.getString("exit"));
        complete = tag.getBoolean("complete");
    }
}
