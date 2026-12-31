package org.sosly.villagetale.gui.ledger;

import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.client.VillageDataManager;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.data.ResidentRecord;
import org.sosly.villagetale.network.packets.serverbound.EndVillagerConversation;

import static org.sosly.villagetale.gui.ledger.LedgerArt.FAINT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.INK;
import static org.sosly.villagetale.gui.ledger.LedgerArt.LEFT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.RED;
import static org.sosly.villagetale.gui.ledger.LedgerArt.RIGHT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.ROW;
import static org.sosly.villagetale.gui.ledger.LedgerArt.TOP;

public final class ResidentRecordScreen extends LedgerSheet {
    private static final String[] TABS = {"stats", "log"};
    private static final ResourceLocation[] HEART = {ResourceLocation.withDefaultNamespace("hud/heart/container"),
            ResourceLocation.withDefaultNamespace("hud/heart/half"), ResourceLocation.withDefaultNamespace("hud/heart/full")};
    private static final ResourceLocation[] FOOD = {ResourceLocation.withDefaultNamespace("hud/food_empty"),
            ResourceLocation.withDefaultNamespace("hud/food_half"), ResourceLocation.withDefaultNamespace("hud/food_full")};
    private static final ResourceLocation ATTRIBUTES = ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "textures/gui/ledger/attributes.png");
    private final VillageDataManager data = VillageDataManager.getInstance();
    private final ResidentRecord record;
    private IVillageCapability village;
    private int page;

    public ResidentRecordScreen(ResidentRecord record) {
        this.record = record;
    }

    @Override
    public void tick() {
        Entity entity = minecraft.level.getEntity(record.entityId());
        IVillageCapability current = data.getVillageData(record.village());
        if (!data.canUse(minecraft.player, record.village()) || current == null || entity == null || !entity.isAlive()
                || minecraft.player.distanceToSqr(entity) > 64 || !current.getResidents().containsKey(entity.getUUID())) {
            onClose();
            return;
        }
        if (current != village) {
            refresh();
        }
        super.tick();
    }

    @Override
    public void removed() {
        super.removed();
        if (minecraft.getConnection() != null) {
            EndVillagerConversation.send(record.entityId());
        }
    }

    @Override
    void layout() {
        village = data.getVillageData(record.village());
        Entity entity = minecraft.level.getEntity(record.entityId());
        if (entity == null || village == null) {
            return;
        }
        Resident resident = village.getResidents().get(entity.getUUID());
        if (resident == null) {
            return;
        }
        tabs(TABS, page == 0 ? 0 : 1, this::turn);
        label(resident.name(), LEFT, 19, 180, INK);
        if (page == 0) {
            stats(resident);
        } else {
            log();
        }
        footer(page, record.pages(), page == 0 ? village.getName() : tr("entries", record.log().size()), this::turn);
    }

    private void turn(int next) {
        if (next != page) {
            page = next;
            navigate();
        }
    }

    private void stats(Resident resident) {
        table(new int[]{LEFT, LEFT + 118, RIGHT}, false);
        fact(0, tr("profession"), MayorsLedgerScreen.profession(resident.profession()));
        assignment(1, "work_zone", resident.workplace(), resident.requiresWorkplace());
        assignment(2, "home_zone", resident.home(), true);
        meter(0, "health", record.health());
        meter(1, "hunger", record.hunger());
        meter(2, "physique", record.physique());
        meter(3, "intellect", record.intellect());
        meter(4, "endurance", record.endurance());
    }

    private void assignment(int row, String key, UUID id, boolean required) {
        int y = TOP + row * ROW;
        label(tr(key), LEFT, y, 118, INK);
        if (required) {
            String name = village.getZones().stream().filter(zone -> zone.getUUID().equals(id)).map(IVillageZone::getName).findFirst().orElse(null);
            label(name == null ? tr("unassigned") : name, LEFT + 118, y, 202, name == null ? RED : INK);
        }
    }

    private void meter(int stat, String key, int value) {
        int y = TOP + (stat + 3) * ROW;
        label(tr(key), LEFT, y, 118, INK);
        draw(graphics -> {
            for (int i = 0; i < 10; i++) {
                int fill = Math.max(0, Math.min(2, value - i * 2));
                icon(graphics, LEFT + 123 + i * 8, y + 4, stat, fill);
            }
        });
    }

    private void icon(GuiGraphics graphics, int x, int y, int stat, int fill) {
        if (stat >= 2) {
            graphics.blit(ATTRIBUTES, x, y, fill * 9, (stat - 2) * 9, 9, 9, 27, 27);
            return;
        }
        ResourceLocation[] sprites = stat == 0 ? HEART : FOOD;
        graphics.blitSprite(sprites[0], x, y, 9, 9);
        if (fill > 0) {
            graphics.blitSprite(sprites[fill], x, y, 9, 9);
        }
    }

    private void log() {
        table(new int[]{LEFT, RIGHT}, false);
        if (record.log().isEmpty()) {
            label(Component.translatable("villagetale.gui.villager_log.empty").getString(), LEFT, TOP, RIGHT - LEFT, FAINT);
            return;
        }
        int y = TOP;
        for (ResidentRecord.Entry entry : record.entries(page)) {
            label(entry.text().getString(), LEFT, y, RIGHT - LEFT, entry.problem() ? RED : INK);
            y += ROW;
        }
    }
}
