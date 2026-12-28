package org.sosly.villagetale.gui.ledger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.gui.ledger.LedgerMenu.Choice;
import org.sosly.villagetale.network.packets.serverbound.CreateZone;
import org.sosly.villagetale.zone.ZoneRegistry;
import org.sosly.villagetale.zone.type.TownHall;

import static org.sosly.villagetale.gui.ledger.LedgerArt.BLUE;
import static org.sosly.villagetale.gui.ledger.LedgerArt.FOOT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.INK;
import static org.sosly.villagetale.gui.ledger.LedgerArt.LEFT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.RIGHT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.ROW;
import static org.sosly.villagetale.gui.ledger.LedgerArt.TOP;
import static org.sosly.villagetale.gui.ledger.LedgerSheet.tr;

final class NewZone {
    private final IZoneShape shape;
    private final List<ResourceLocation> types = new ArrayList<>();
    private ResourceLocation type;
    private String name = Component.translatable("villagetale.gui.new_zone.default_name").getString();

    NewZone(IZoneShape shape) {
        this.shape = shape;
        for (ResourceLocation key : ZoneRegistry.INSTANCE.getZoneTypeIDs()) {
            if (!key.equals(TownHall.ID)) {
                types.add(key);
            }
        }
        types.sort(Comparator.comparing(MayorsLedgerScreen::zoneType, String.CASE_INSENSITIVE_ORDER));
        if (!types.isEmpty()) {
            type = types.get(0);
        }
    }

    void layout(LedgerSheet sheet, UUID villageId, Runnable back) {
        sheet.name(name, value -> name = value);
        sheet.title(tr("new_zone"));
        sheet.table(new int[]{LEFT, 154, RIGHT}, false);
        sheet.fact(0, tr("type"), "");
        int row = 1;
        for (ZoneFacts.Fact fact : ZoneFacts.boundaries(shape)) {
            sheet.fact(row++, fact.label(), fact.value());
        }
        sheet.back(back);
        if (type == null) {
            sheet.label(tr("no_choices"), 154, TOP, 202, INK);
            return;
        }
        sheet.cell(154, TOP, 202, MayorsLedgerScreen.zoneType(type), INK, () -> {
            List<Choice> choices = types.stream().map(key -> new Choice(MayorsLedgerScreen.zoneType(key), key.equals(type), () -> {
                type = key;
                sheet.refresh();
            })).toList();
            sheet.popup(154, TOP, 202, choices);
        });
        String save = Component.translatable("villagetale.gui.new_zone.save").getString();
        sheet.control(RIGHT - 76, FOOT, 76, ROW, save, () -> {
            CreateZone.send(villageId, name, type, shape);
            back.run();
        }, (graphics, hover) -> sheet.text(graphics, save, RIGHT - 70, FOOT + 4, 65, hover ? INK : BLUE));
    }
}
