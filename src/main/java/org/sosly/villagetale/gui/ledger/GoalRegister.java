package org.sosly.villagetale.gui.ledger;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.gui.ledger.LedgerArt.ActionIcon;
import org.sosly.villagetale.gui.ledger.LedgerSheet.Action;
import org.sosly.villagetale.gui.ledger.LedgerSheet.Control;
import org.sosly.villagetale.gui.ledger.Register.Row;
import org.sosly.villagetale.network.packets.serverbound.UpdateProductionGoals;

import static org.sosly.villagetale.gui.ledger.LedgerArt.BLUE;
import static org.sosly.villagetale.gui.ledger.LedgerArt.INK;
import static org.sosly.villagetale.gui.ledger.LedgerArt.LEFT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.RIGHT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.ROW;
import static org.sosly.villagetale.gui.ledger.LedgerArt.TOP;
import static org.sosly.villagetale.gui.ledger.LedgerSheet.HEADER;
import static org.sosly.villagetale.gui.ledger.LedgerSheet.tr;

final class GoalRegister {
    private static final int[] COLUMNS = {LEFT, GoalMinimum.COLUMN, RIGHT};
    private final Register goals = new Register(1);
    private final Map<ResourceLocation, Integer> pending = new HashMap<>();
    private Register picker;
    private ResourceLocation deleting;
    private Control save;

    boolean adding() {
        return picker != null;
    }

    void close() {
        deleting = null;
        picker = null;
        pending.clear();
        save = null;
    }

    void layout(LedgerSheet sheet, IVillageCapability village) {
        Map<ResourceLocation, Integer> targets = village.getProduction().targets();
        Register register = adding() ? picker : goals;
        List<Row<ResourceLocation>> rows = rows(targets);
        Register.Results<ResourceLocation> results = sheet.register(register, rows, adding() ? "items" : "goals");
        if (deleting != null && results.rows().stream().noneMatch(row -> row.id().equals(deleting))) {
            deleting = null;
        }
        header(sheet, village.getUUID());
        sheet.filter(tr(adding() ? "filter_items" : "filter_goals"), register);
        sheet.headings(register, COLUMNS, "item", "minimum");
        int y = TOP + ROW;
        for (var row : results.rows()) {
            entry(sheet, village.getUUID(), row, y);
            y += ROW;
        }
    }

    private List<Row<ResourceLocation>> rows(Map<ResourceLocation, Integer> targets) {
        if (!adding()) {
            return targets.entrySet().stream().map(entry -> row(entry.getKey(), entry.getValue())).toList();
        }
        pending.keySet().removeAll(targets.keySet());
        return BuiltInRegistries.ITEM.keySet().stream().filter(id -> !targets.containsKey(id) && BuiltInRegistries.ITEM.get(id) != Items.AIR)
                .map(id -> row(id, pending.get(id))).toList();
    }

    private static Row<ResourceLocation> row(ResourceLocation id, Integer quantity) {
        String name = BuiltInRegistries.ITEM.get(id).getDescription().getString();
        return new Row<>(id, List.of(name, quantity == null ? "" : quantity.toString()), false);
    }

    private void header(LedgerSheet sheet, UUID village) {
        if (adding()) {
            save = sheet.control(RIGHT - 94, HEADER, 94, ROW, saveLabel(), () -> {
                UpdateProductionGoals.add(village, Map.copyOf(pending));
                back(sheet);
            }, (graphics, hover) -> {
                String label = saveLabel();
                int labelWidth = Minecraft.getInstance().font.width(label);
                int width = Math.min(76, labelWidth);
                save.tip = labelWidth > width;
                LedgerArt.sprite(graphics, RIGHT - width - 15, HEADER + 4, 100, 130, 9, 8);
                sheet.fit(graphics, label, RIGHT - width - 2, HEADER + 4, width, BLUE);
            });
            save.active = !pending.isEmpty();
            save.link = true;
            sheet.back(() -> back(sheet));
            return;
        }
        if (deleting != null) {
            sheet.confirm(tr("confirm_goal"), () -> {
                UpdateProductionGoals.remove(village, deleting);
                confirm(sheet, null);
            }, () -> confirm(sheet, null));
            return;
        }
        sheet.actions(new Action(tr("add_goal"), ActionIcon.ADD, () -> {
            picker = new Register(1);
            sheet.navigate();
        }));
    }

    private String saveLabel() {
        return tr("save_goals", pending.size());
    }

    private void back(LedgerSheet sheet) {
        close();
        sheet.navigate();
    }

    private void confirm(LedgerSheet sheet, ResourceLocation item) {
        deleting = item;
        sheet.refresh();
    }

    private void entry(LedgerSheet sheet, UUID village, Row<ResourceLocation> row, int y) {
        ResourceLocation id = row.id();
        String name = row.columns().get(0);
        ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(id));
        String amount = row.columns().get(1);
        GoalMinimum field = sheet.minimum(y, name, amount.isEmpty() ? null : Integer.valueOf(amount));
        sheet.draw(graphics -> {
            boolean selected = id.equals(deleting) || adding() && (field.isFocused() || !field.getValue().isEmpty());
            if (selected) {
                graphics.fill(LEFT, y + 1, RIGHT, y + ROW, LedgerArt.WASH);
            }
            graphics.renderItem(icon, LEFT + 4, y);
            sheet.text(graphics, name, LEFT + 24, y + 4, GoalMinimum.COLUMN - LEFT - 29, selected ? BLUE : INK);
        });
        Control remove = sheet.control(RIGHT - 18, y, 18, ROW, tr(adding() ? "unset_goal" : "delete_goal", name), () -> {
            if (adding()) {
                field.setValue("");
                sheet.refresh();
                return;
            }
            confirm(sheet, id);
        }, (graphics, hover) -> ActionIcon.DELETE.draw(graphics, RIGHT - 14, y + 4, hover));
        remove.tip = true;
        if (adding()) {
            remove.visible = !amount.isEmpty();
            field.setResponder(value -> draft(id, value, remove));
        } else {
            field.onCommit(value -> UpdateProductionGoals.edit(village, id, value));
        }
    }

    private void draft(ResourceLocation id, String value, Control remove) {
        if (value.isEmpty()) {
            pending.remove(id);
        } else {
            pending.put(id, Integer.valueOf(value));
        }
        remove.visible = !value.isEmpty();
        save.active = !pending.isEmpty();
        save.setMessage(Component.literal(saveLabel()));
    }
}
