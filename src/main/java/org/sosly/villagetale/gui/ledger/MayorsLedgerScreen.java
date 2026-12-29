package org.sosly.villagetale.gui.ledger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.client.VillageDataManager;
import org.sosly.villagetale.client.ZoneCreationManager;
import org.sosly.villagetale.client.ZoneCreationManager.CreationMode;
import org.sosly.villagetale.data.LedgerDetails;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.gui.ledger.LedgerArt.ActionIcon;
import org.sosly.villagetale.gui.ledger.LedgerMenu.Choice;
import org.sosly.villagetale.gui.ledger.Register.Row;
import org.sosly.villagetale.helper.HomeBeds;
import org.sosly.villagetale.helper.LedgerSession.Mode;
import org.sosly.villagetale.network.packets.serverbound.AssignBed;
import org.sosly.villagetale.network.packets.serverbound.ReplanZone;
import org.sosly.villagetale.network.packets.serverbound.SetLedgerMode;
import org.sosly.villagetale.network.packets.serverbound.UpdateVillageInfo;
import org.sosly.villagetale.network.packets.serverbound.UpdateVillagerAssignment;
import org.sosly.villagetale.network.packets.serverbound.UpdateVillagerAssignment.Field;
import org.sosly.villagetale.profession.ProfessionRegistry;
import org.sosly.villagetale.zone.type.Home;

import static org.sosly.villagetale.gui.ledger.LedgerArt.BLUE;
import static org.sosly.villagetale.gui.ledger.LedgerArt.FAINT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.FOOT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.INK;
import static org.sosly.villagetale.gui.ledger.LedgerArt.LEFT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.RED;
import static org.sosly.villagetale.gui.ledger.LedgerArt.RIGHT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.ROW;
import static org.sosly.villagetale.gui.ledger.LedgerArt.TOP;

public final class MayorsLedgerScreen extends LedgerSheet {
    private enum Section { VILLAGE, PEOPLE, PLACES }

    private static final int[] PEOPLE = {LEFT, 108, 181, 268, RIGHT};
    private static final int[] PLACES = {LEFT, 190, 283, RIGHT};
    private static final int[] BED_PICKER = {LEFT, 216, RIGHT};
    private static final String[] TABS = {"village", "people", "places"};
    private final UUID id;
    private final BlockPos bed;
    private final VillageDataManager data = VillageDataManager.getInstance();
    private final Register people = new Register();
    private final Register places = new Register();
    private final Map<UUID, IVillageZone> zones = new HashMap<>();
    private Section current = Section.VILLAGE;
    private IVillageCapability village;
    private LedgerDetails details;
    private ZoneRecord record;
    private NewZone creation;

    public MayorsLedgerScreen(UUID villageId, @Nullable BlockPos bed) {
        id = villageId;
        this.bed = bed;
    }

    @Override
    public void removed() {
        super.removed();
        if (!ZoneCreationManager.getInstance().isActive() && minecraft.getConnection() != null) {
            SetLedgerMode.send(Mode.CLOSED);
        }
    }

    @Override
    public void tick() {
        if (!data.inVillage(minecraft.player, id) || data.getVillageData(id) == null) {
            onClose();
            return;
        }
        if (village != data.getVillageData(id)) {
            if (record != null && data.getVillageData(id).getZones().stream().noneMatch(zone -> record.id().equals(zone.getUUID()))) {
                backToPlaces();
            }
            refresh();
        }
        super.tick();
    }

    @Override
    void layout() {
        village = data.getVillageData(id);
        details = data.details();
        if (village == null || details == null) {
            return;
        }
        if (bed != null) {
            bedPicker();
            return;
        }
        zones.clear();
        village.getZones().forEach(zone -> zones.put(zone.getUUID(), zone));
        tabs(TABS, current.ordinal(), index -> switchTo(Section.values()[index]));
        switch (current) {
            case VILLAGE -> villageRecord();
            case PEOPLE -> residents();
            default -> places();
        }
    }

    private void bedPicker() {
        draw(graphics -> LedgerArt.book(graphics, 0));
        IVillageZone home = HomeBeds.zoneAt(village, bed);
        if (home == null) {
            label(tr("bed_outside_home"), LEFT, TOP, RIGHT - LEFT, RED);
            return;
        }
        List<Resident> residents = village.getResidents().values().stream().filter(person -> home.getUUID().equals(person.home())).toList();
        String owner = residents.stream().filter(person -> bed.equals(person.bed())).map(Resident::name).findFirst().orElse(tr("unassigned"));
        filter(tr("assign_bed"), people);
        label(tr("bed_owner", owner), LEFT + 184, HEADER, 136, BLUE);
        label(home.getName(), LEFT, FOOT, 116, FAINT);
        headings(people, BED_PICKER, "name", "profession");
        if (residents.isEmpty()) {
            label(tr("empty_home"), LEFT, TOP + ROW, RIGHT - LEFT, FAINT);
            return;
        }
        List<Row> rows = residents.stream()
                .map(person -> new Row(person.id(), List.of(person.name(), profession(person.profession())), false)).toList();
        Register.Results results = register(people, rows, "residents");
        for (int i = 0; i < results.rows().size(); i++) {
            bedChoice(results.rows().get(i), TOP + ROW * (i + 1));
        }
    }

    private void bedChoice(Row row, int y) {
        int split = BED_PICKER[1];
        boolean selected = bed.equals(village.getResidents().get(row.id()).bed());
        String name = row.columns().get(0);
        String job = row.columns().get(1);
        String action = tr(selected ? "bed_owner" : "assign_bed_to", name + ", " + job);
        control(LEFT, y, RIGHT - LEFT, ROW, action, () -> {
            if (!selected) {
                AssignBed.send(id, bed, row.id());
            }
            onClose();
        }, (graphics, hover) -> {
            if (selected) {
                graphics.fill(LEFT, y, RIGHT, y + ROW, LedgerArt.WASH);
            }
            text(graphics, name, LEFT + 5, y + 4, split - LEFT - 10, selected || hover ? BLUE : INK);
            text(graphics, job, split + 5, y + 4, RIGHT - split - 10, INK);
        }).link = true;
    }

    private void switchTo(Section section) {
        if (current == section && record == null && creation == null) {
            return;
        }
        navigate();
        current = section;
        record = null;
        creation = null;
    }

    private void backToPlaces() {
        switchTo(Section.PLACES);
    }

    private void villageRecord() {
        name(village.getName(), value -> UpdateVillageInfo.send(id, value));
        table(new int[]{LEFT, 154, RIGHT}, false);
        List<IVillageZone> homes = zones.values().stream().filter(zone -> zone.getType() instanceof Home).toList();
        int beds = homes.stream().mapToInt(zone -> Math.max(0, details.count(zone.getUUID()))).sum();
        long workplaces = zones.keySet().stream().filter(zone -> !details.choices(zone, "jobs").isEmpty()).count();
        long unemployed = village.getResidents().values().stream().filter(resident -> resident.workplace() == null).count();
        fact(0, tr("mayor"), minecraft.getUser().getName());
        fact(1, tr("residents"), tr("population", village.getResidents().size(), unemployed));
        fact(2, tr("homes"), tr("housing", homes.size(), beds));
        fact(3, tr("workplaces"), Long.toString(workplaces));
    }

    private void residents() {
        filter(tr("filter_residents"), people);
        headings(people, PEOPLE, "name", "profession", "home", "workplace");
        List<Row> rows = village.getResidents().values().stream().map(this::residentRow).toList();
        Register.Results results = register(people, rows, "residents");
        int y = TOP + ROW;
        for (Row row : results.rows()) {
            resident(row, y);
            y += ROW;
        }
        long count = rows.stream().filter(Row::needsAttention).count();
        String label = tr("attention", count);
        int width = results.pages() == 1 ? 196 : 110;
        control(LEFT, FOOT, width, ROW, label, () -> {
            people.toggleAttention();
            refresh();
        }, (graphics, hover) -> {
            LedgerArt.checkbox(graphics, LEFT + 4, FOOT + 4, people.attention());
            fit(graphics, label, LEFT + 17, FOOT + 4, width - 17, hover ? RED : FAINT);
        });
    }

    private Row residentRow(Resident resident) {
        String home = zoneName(resident.home());
        String work = resident.requiresWorkplace() ? zoneName(resident.workplace()) : "";
        return new Row(resident.id(), List.of(resident.name(), profession(resident.profession()), home, work), resident.needsAttention());
    }

    private String zoneName(UUID zoneId) {
        IVillageZone zone = zones.get(zoneId);
        return zone == null ? tr("unassigned") : zone.getName();
    }

    static String profession(ResourceLocation job) {
        return Component.translatable(job.toLanguageKey("profession")).getString();
    }

    private void resident(Row row, int y) {
        Resident person = village.getResidents().get(row.id());
        label(person.name(), LEFT, y, PEOPLE[1] - LEFT, INK);
        for (Field field : Field.values()) {
            if (field == Field.WORKPLACE && !person.requiresWorkplace()) {
                continue;
            }
            int col = field.ordinal() + 1;
            int x = PEOPLE[col];
            int width = PEOPLE[col + 1] - x;
            boolean missing = field == Field.HOME && person.home() == null || field == Field.WORKPLACE && person.workplace() == null;
            cell(x, y, width, row.columns().get(col), missing ? RED : INK, () -> popup(x, y, width, choices(person, field)));
        }
    }

    private List<Choice> choices(Resident person, Field field) {
        List<Choice> options = new ArrayList<>();
        if (field == Field.PROFESSION) {
            for (ResourceLocation job : ProfessionRegistry.INSTANCE.getProfessionIDs()) {
                options.add(new Choice(profession(job), job.equals(person.profession()),
                        () -> UpdateVillagerAssignment.profession(id, person.id(), job)));
            }
        } else {
            UUID selected = field == Field.HOME ? person.home() : person.workplace();
            for (IVillageZone zone : zones.values()) {
                UUID target = zone.getUUID();
                boolean valid = field == Field.HOME ? zone.getType() instanceof Home : details.choices(target, "jobs").contains(person.profession());
                if (valid) {
                    options.add(new Choice(zone.getName(), target.equals(selected),
                            () -> UpdateVillagerAssignment.assign(id, person.id(), field, target)));
                }
            }
        }
        options.sort(Comparator.comparing(Choice::label, String.CASE_INSENSITIVE_ORDER));
        if (options.isEmpty()) {
            options.add(new Choice(tr("no_choices"), false, null));
        }
        if (field != Field.PROFESSION) {
            boolean empty = field == Field.HOME ? person.home() == null : person.workplace() == null;
            options.add(new Choice(tr("unassigned"), empty, () -> UpdateVillagerAssignment.assign(id, person.id(), field, null)));
        }
        return options;
    }

    private void places() {
        if (creation != null) {
            creation.layout(this, id, this::backToPlaces);
            return;
        }
        if (record != null && zones.containsKey(record.id())) {
            IVillageZone zone = zones.get(record.id());
            record.layout(this, village, zone, details, this::backToPlaces, () -> replan(zone));
            return;
        }
        String add = Component.translatable("villagetale.gui.add_zone.title").getString();
        actions(new Action(add, ActionIcon.ADD, this::shapeMenu));
        filter(tr("filter_zones"), places);
        headings(places, PLACES, "zone_name", "type", "shape");
        List<Row> rows = zones.values().stream().map(zone -> new Row(zone.getUUID(), List.of(zone.getName(),
                zoneType(zone.getType().getID()), shape(zone.getShape())), false)).toList();
        Register.Results results = register(places, rows, "zones");
        for (int i = 0; i < results.rows().size(); i++) {
            Row row = results.rows().get(i);
            int y = TOP + ROW * (i + 1);
            String name = row.columns().get(0);
            control(LEFT, y, PLACES[1] - LEFT, ROW, name, () -> {
                navigate();
                record = new ZoneRecord(row.id());
            }, (graphics, hover) -> text(graphics, name, LEFT + 5, y + 4, PLACES[1] - LEFT - 10, hover ? BLUE : INK)).link = true;
            label(row.columns().get(1), PLACES[1], y, PLACES[2] - PLACES[1], INK);
            label(row.columns().get(2), PLACES[2], y, RIGHT - PLACES[2], INK);
        }
    }

    private void replan(IVillageZone zone) {
        ZoneCreationManager.getInstance().replan(id, zone.getShape(), shape -> {
            ReplanZone.send(id, zone.getUUID(), shape);
            minecraft.setScreen(this);
        });
        onClose();
    }

    static String zoneType(ResourceLocation type) {
        return Component.translatable(type.getNamespace() + ".zone." + type.getPath()).getString();
    }

    static String shape(IZoneShape shape) {
        return Component.translatable("villagetale.gui.add_zone." + shape.getID().getPath()).getString();
    }

    private void shapeMenu() {
        popup(RIGHT - 85, HEADER, 85, List.of(shapeChoice("box", CreationMode.BOX_FIRST_CORNER),
                shapeChoice("cylinder", CreationMode.CYLINDER_CENTER), shapeChoice("point", CreationMode.POINT),
                shapeChoice("route", CreationMode.ROUTE_WAYPOINTS)));
    }

    private Choice shapeChoice(String name, CreationMode mode) {
        String label = Component.translatable("villagetale.gui.add_zone." + name).getString();
        return new Choice(label, false, () -> {
            ZoneCreationManager.getInstance().start(id, mode, shape -> {
                navigate();
                creation = new NewZone(shape);
                minecraft.setScreen(this);
            });
            onClose();
        });
    }

    private void headings(Register register, int[] columns, String... keys) {
        table(columns, true);
        for (int i = 0; i < keys.length; i++) {
            int index = i;
            int x = columns[i];
            int width = columns[i + 1] - x;
            String heading = tr(keys[i]);
            control(x, TOP, width, ROW, heading, () -> {
                register.sort(index);
                refresh();
            }, (graphics, hover) -> {
                int direction = register.direction(index);
                text(graphics, heading, x + 5, TOP + 4, width - 16, BLUE);
                if (direction != 0 || hover) {
                    LedgerArt.triangle(graphics, x + width - 10, TOP + 7, BLUE, direction >= 0);
                }
            });
        }
    }

    private Register.Results register(Register register, List<Row> rows, String noun) {
        Register.Results results = register.select(rows);
        if (results.total() == 0) {
            label(tr(register.attention() && register.query().isBlank() ? "no_attention" : "no_matches"), LEFT, TOP + ROW, 320, FAINT);
        }
        footer(results.page(), results.pages(), tr(noun + (results.total() == 1 ? "_single" : "_total"), results.total()), page -> {
            register.turn(page);
            navigate();
        });
        return results;
    }
}
