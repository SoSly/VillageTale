package org.sosly.villagetale.gui.ledger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.ZoneSetting;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.data.LedgerDetails;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.gui.ledger.LedgerArt.ActionIcon;
import org.sosly.villagetale.gui.ledger.LedgerSheet.Action;
import org.sosly.villagetale.network.packets.serverbound.AdjustZoneSetting;
import org.sosly.villagetale.network.packets.serverbound.DeleteZone;
import org.sosly.villagetale.network.packets.serverbound.UpdateZoneFilters;
import org.sosly.villagetale.network.packets.serverbound.UpdateZoneFilters.FilterType;
import org.sosly.villagetale.network.packets.serverbound.UpdateZoneName;
import org.sosly.villagetale.zone.shape.Route;
import org.sosly.villagetale.zone.type.Home;
import org.sosly.villagetale.zone.type.MineEntrance;
import org.sosly.villagetale.zone.type.TownHall;

import static org.sosly.villagetale.gui.ledger.LedgerArt.BLUE;
import static org.sosly.villagetale.gui.ledger.LedgerArt.FAINT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.INK;
import static org.sosly.villagetale.gui.ledger.LedgerArt.LEFT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.RED;
import static org.sosly.villagetale.gui.ledger.LedgerArt.RIGHT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.ROW;
import static org.sosly.villagetale.gui.ledger.LedgerArt.TOP;
import static org.sosly.villagetale.gui.ledger.LedgerSheet.tr;

final class ZoneRecord {
    private static final int VALUE = 154;
    private static final int SECOND = 212;
    private final UUID id;
    private final List<Page> pages = new ArrayList<>();
    private final List<IntConsumer> facts = new ArrayList<>();
    private int page;
    private int overviewPages;
    private boolean confirming;
    private LedgerSheet sheet;
    private UUID villageId;
    private IVillageZone zone;

    private record Page(String title, Runnable render) {}

    ZoneRecord(UUID id) {
        this.id = id;
    }

    UUID id() {
        return id;
    }

    void layout(LedgerSheet sheet, IVillageCapability village, IVillageZone zone, LedgerDetails details, Runnable back, Runnable replan) {
        this.sheet = sheet;
        this.villageId = village.getUUID();
        this.zone = zone;
        if (!(zone.getType() instanceof TownHall)) {
            actions(replan);
        }
        sheet.name(zone.getName(), value -> UpdateZoneName.send(villageId, id, value));
        sheet.back(back);
        pages.clear();
        facts.clear();
        facts.add(row -> sheet.fact(row, tr("type"), MayorsLedgerScreen.zoneType(zone.getType().getID())));
        for (ZoneFacts.Fact fact : ZoneFacts.boundaries(zone.getShape())) {
            facts.add(row -> sheet.fact(row, fact.label(), fact.value()));
        }
        int count = details.count(id);
        if (count >= 0) {
            String key = zone.getType() instanceof Home ? "beds" : "stations";
            facts.add(row -> sheet.fact(row, tr(key), Integer.toString(count)));
        }
        if (zone.getShape() instanceof Route route) {
            jump(tr("waypoints"), Integer.toString(route.getPath().size()));
            list(tr("waypoints"), tr("waypoint"), tr("position"), route.getPath().size(), (index, y) -> {
                sheet.label(Integer.toString(index + 1), LEFT, y, SECOND - LEFT, INK);
                sheet.label(route.getPath().get(index).toShortString(), SECOND, y, RIGHT - SECOND, INK);
            });
        }
        assignments(village, details);
        if (details.has(id, "items")) {
            filters(FilterType.ITEM, details.choices(id, "items"));
        }
        if (details.has(id, "entities")) {
            filters(FilterType.ENTITY, details.choices(id, "entities"));
        }
        for (ZoneSetting setting : zone.getType().getSettings(zone.getShape())) {
            facts.add(row -> setting(row, setting));
        }
        if (!details.choices(id, "jobs").isEmpty()) {
            facts.add(this::depositLocally);
        }
        paginateFacts();
        page = Math.min(page, pages.size() - 1);
        Page current = pages.get(page);
        current.render().run();
        sheet.footer(page, pages.size(), current.title(), this::turn);
    }

    private void paginateFacts() {
        int capacity = Register.CAPACITY + 1;
        overviewPages = 0;
        for (int i = 0; i < facts.size(); i += capacity) {
            int offset = i;
            pages.add(overviewPages++, new Page(tr("overview"), () -> {
                sheet.table(new int[]{LEFT, VALUE, RIGHT}, false);
                for (int row = 0; row < capacity && row + offset < facts.size(); row++) {
                    facts.get(row + offset).accept(row);
                }
            }));
        }
    }

    private void turn(int target) {
        confirming = false;
        page = target;
        sheet.navigate();
    }

    private void jump(String label, String value) {
        int target = pages.size();
        facts.add(row -> {
            int y = TOP + row * ROW;
            sheet.label(label, LEFT, y, VALUE - LEFT, INK);
            sheet.control(VALUE, y, RIGHT - VALUE, ROW, label, () -> turn(target + overviewPages), (graphics, hover) -> {
                sheet.text(graphics, value, VALUE + 5, y + 4, RIGHT - VALUE - 20, BLUE);
                for (int i = 0; i < 9; i++) {
                    int x = RIGHT - 7 - Math.abs(4 - i);
                    graphics.fill(x, y + 4 + i, x + 2, y + 5 + i, 0xFF1C4373);
                }
            });
        });
    }

    private void assignments(IVillageCapability village, LedgerDetails details) {
        List<Resident> assigned = village.getResidents().values().stream().filter(person -> person.assignedTo(id))
                .sorted(Comparator.comparing(Resident::name, String.CASE_INSENSITIVE_ORDER).thenComparing(Resident::id)).toList();
        if (assigned.isEmpty() && !(zone.getType() instanceof Home) && details.choices(id, "jobs").isEmpty()) {
            facts.add(row -> sheet.fact(row, tr("assigned"), "0"));
            return;
        }
        jump(tr("assigned"), Integer.toString(assigned.size()));
        list(tr("assignments"), tr("assigned"), tr("profession"), assigned.size(), (index, y) -> {
            Resident person = assigned.get(index);
            sheet.label(person.name(), LEFT, y, SECOND - LEFT, INK);
            sheet.label(MayorsLedgerScreen.profession(person.profession()), SECOND, y, RIGHT - SECOND, INK);
        });
    }

    private void list(String title, String first, String second, int count, BiConsumer<Integer, Integer> entry) {
        list(title, first, second, count, null, entry);
    }

    private void list(String title, String first, String second, int count, Runnable header, BiConsumer<Integer, Integer> entry) {
        for (int i = 0; i < Math.max(count, 1); i += Register.CAPACITY) {
            int start = i;
            pages.add(new Page(title, () -> {
                sheet.table(new int[]{LEFT, SECOND, RIGHT}, true);
                sheet.label(first, LEFT, TOP, SECOND - LEFT, BLUE);
                sheet.label(second, SECOND, TOP, RIGHT - SECOND - (header == null ? 0 : 67), BLUE);
                if (header != null) {
                    header.run();
                }
                if (count == 0) {
                    sheet.label(tr("no_matches"), LEFT, TOP + ROW, SECOND - LEFT, FAINT);
                }
                for (int n = start; n < Math.min(start + Register.CAPACITY, count); n++) {
                    entry.accept(n, TOP + (n - start + 1) * ROW);
                }
            }));
        }
    }

    private void filters(FilterType type, List<ResourceLocation> options) {
        boolean items = type == FilterType.ITEM;
        Set<ResourceLocation> selected = new HashSet<>();
        if (items) {
            zone.getFilter().forEach(stack -> selected.add(BuiltInRegistries.ITEM.getKey(stack.getItem())));
        } else {
            selected.addAll(zone.getEntityTypeFilter());
        }
        List<ResourceLocation> choices = options.stream().distinct().sorted(Comparator.comparing(
                key -> filterName(type, key), String.CASE_INSENSITIVE_ORDER)).toList();
        String title = tr(items ? "item_filters" : "animal_filters");
        String summary = selected.isEmpty() ? tr("none") : tr("selected", selected.size());
        if (selected.size() <= 3 && !selected.isEmpty()) {
            summary = String.join(", ", selected.stream().map(key -> filterName(type, key)).sorted().toList());
        }
        jump(title, summary);
        list(title, tr(items ? "item" : "animal"), tr("included"), choices.size(), () -> {
            String clear = Component.translatable("villagetale.gui.filter.clear_all").getString();
            sheet.control(RIGHT - 67, TOP, 67, ROW, clear, () -> {
                selected.clear();
                UpdateZoneFilters.send(villageId, id, type, List.of());
            }, (graphics, hover) -> sheet.text(graphics, clear, RIGHT - 62, TOP + 4, 57, hover ? RED : BLUE));
        }, (index, y) -> {
            ResourceLocation key = choices.get(index);
            String name = filterName(type, key);
            sheet.control(LEFT, y, RIGHT - LEFT, ROW, name, () -> {
                if (!selected.remove(key)) {
                    selected.add(key);
                }
                UpdateZoneFilters.send(villageId, id, type, new ArrayList<>(selected));
            }, (graphics, hover) -> {
                sheet.text(graphics, name, LEFT + 5, y + 4, SECOND - LEFT - 10, INK);
                LedgerArt.checkbox(graphics, SECOND + 5, y + 4, selected.contains(key));
            });
        });
    }

    private String filterName(FilterType type, ResourceLocation key) {
        if (type == FilterType.ITEM) {
            return BuiltInRegistries.ITEM.get(key).getDescription().getString();
        }
        return BuiltInRegistries.ENTITY_TYPE.get(key).getDescription().getString();
    }

    private void depositLocally(int row) {
        ResourceLocation key = ZoneSetting.DEPOSIT_LOCALLY.id();
        boolean enabled = zone.getConfiguration(key) == 1;
        String label = tr("deposit_locally");
        int y = TOP + row * ROW;
        String state = Component.translatable(enabled ? "options.on" : "options.off").getString();
        sheet.control(LEFT, y, RIGHT - LEFT, ROW, label + ": " + state,
                () -> AdjustZoneSetting.send(villageId, id, key, enabled ? -1 : 1), (graphics, hover) -> {
                    sheet.text(graphics, label, LEFT + 5, y + 4, VALUE - LEFT - 10, INK);
                    LedgerArt.checkbox(graphics, VALUE + 5, y + 4, enabled);
                });
    }

    private void setting(int row, ZoneSetting setting) {
        int value = zone.getConfiguration(setting.id());
        String label = Component.translatable(setting.id().getNamespace() + ".zone_setting." + setting.id().getPath()).getString();
        String shown = zone.getType() instanceof MineEntrance ? MineEntrance.label(setting.id(), value).getString() : Integer.toString(value);
        int y = TOP + row * ROW;
        sheet.label(label, LEFT, y, VALUE - LEFT, INK);
        sheet.label(shown, VALUE + 19, y, 85, INK);
        step(VALUE + 2, y, label, setting, value, -1);
        step(VALUE + 104, y, label, setting, value, 1);
    }

    private void step(int x, int y, String label, ZoneSetting setting, int value, int delta) {
        boolean active = setting.accepts(value + delta) && !(zone.getType() instanceof MineEntrance mine && mine.isLocked());
        String action = tr(delta < 0 ? "lower" : "raise", label);
        LedgerSheet.Control button = sheet.control(x, y, ROW, ROW, action,
                () -> AdjustZoneSetting.send(villageId, id, setting.id(), delta), (graphics, hover) -> {
                    graphics.setColor(1, 1, 1, active ? 1 : .35F);
                    LedgerArt.sprite(graphics, x + 3, y + 4, (delta < 0 ? 82 : 64) + (hover ? 9 : 0), 130, 9, 9);
                    graphics.setColor(1, 1, 1, 1);
                });
        button.active = active;
        button.repeat = true;
        button.tip = true;
    }

    private void actions(Runnable replan) {
        if (confirming) {
            sheet.confirm(tr("confirm_delete"), () -> DeleteZone.send(villageId, id), () -> confirmDeletion(false));
            return;
        }
        String delete = Component.translatable("villagetale.gui.zone_list.delete").getString();
        sheet.actions(new Action(tr("replan_zone"), ActionIcon.REPLAN, replan),
                new Action(delete, ActionIcon.DELETE, () -> confirmDeletion(true)));
    }

    private void confirmDeletion(boolean value) {
        confirming = value;
        sheet.refresh();
    }
}
