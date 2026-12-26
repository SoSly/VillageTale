package org.sosly.villagetale.gui.pages;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.ZoneSetting;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.client.VillageDataManager;
import org.sosly.villagetale.gui.LedgerScreen;
import org.sosly.villagetale.gui.components.RepeatingButton;
import org.sosly.villagetale.network.packets.serverbound.AdjustZoneSetting;
import org.sosly.villagetale.zone.type.MineEntrance;

public class ZoneVillagersPage extends AbstractLedgerPage {
    private static final int TEXT_Y_OFFSET = 16;
    private static final int BUTTON_SIZE = 12;
    private static final int SETTING_HEIGHT = 40;

    private final int zoneIndex;
    private final List<SettingRow> rows = new ArrayList<>();

    public ZoneVillagersPage(LedgerScreen screen, UUID villageId, int zoneIndex) {
        super(screen, villageId);
        this.zoneIndex = zoneIndex;
    }

    @Override
    public void attach(int uStart, int vStart) {
        super.attach(uStart, vStart);
        rows.clear();
        IVillageZone zone = currentZone(VillageDataManager.getInstance().getVillageData(villageId));
        if (zone == null || zone.getType() == null || zone.getShape() == null) {
            return;
        }
        int y = vStart + TEXT_Y_OFFSET + 2 * LINE_HEIGHT;
        for (ZoneSetting setting : zone.getType().getSettings(zone.getShape())) {
            Button minus = stepButton(zone, setting, uStart, y + LINE_HEIGHT, -1);
            Button plus = stepButton(zone, setting, uStart + LedgerScreen.CONTENT_WIDTH - BUTTON_SIZE, y + LINE_HEIGHT, 1);
            rows.add(new SettingRow(zone.getUUID(), setting, y, minus, plus));
            y += SETTING_HEIGHT;
        }
    }

    private Button stepButton(IVillageZone zone, ZoneSetting setting, int x, int y, int step) {
        Button button = new RepeatingButton(x, y, BUTTON_SIZE, Component.literal(step < 0 ? "-" : "+"),
                b -> AdjustZoneSetting.send(villageId, zone.getUUID(), setting.id(), step));
        addRenderableWidget(button);
        return button;
    }

    @Override
    public void tick() {
        if (screen.isDragging() && screen.getMinecraft().isWindowActive() && screen.getFocused() instanceof RepeatingButton button) {
            button.tick();
        }
    }

    private IVillageZone currentZone(IVillageCapability village) {
        if (village == null) {
            return null;
        }
        List<IVillageZone> zones = village.getZones();
        return zoneIndex >= 0 && zoneIndex < zones.size() ? zones.get(zoneIndex) : null;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        IVillageCapability village = VillageDataManager.getInstance().getVillageData(villageId);
        IVillageZone zone = currentZone(village);
        LocalPlayer player = screen.getMinecraft().player;
        boolean owner = village != null && player != null && village.hasPermission(player.getUUID(), IVillageCapability.Permission.OWNER);
        if (zone != null) {
            String villagers = "Villagers: " + zone.getAssignedVillagers().size();
            guiGraphics.drawString(font, Component.literal(villagers), uStart, vStart + TEXT_Y_OFFSET, 0, false);
        }
        for (SettingRow row : rows) {
            boolean visible = zone != null && row.zoneId().equals(zone.getUUID())
                    && zone.getType().getSettings(zone.getShape()).contains(row.setting());
            row.minus().visible = visible;
            row.plus().visible = visible;
            if (!visible) {
                continue;
            }
            ZoneSetting setting = row.setting();
            int value = zone.getConfiguration(setting.id());
            boolean editable = owner && !(zone.getType() instanceof MineEntrance mine && mine.isLocked());
            row.minus().active = editable && value > setting.minimum();
            row.plus().active = editable && value < setting.maximum();
            Component label = Component.translatable(setting.id().getNamespace() + ".zone_setting." + setting.id().getPath());
            guiGraphics.drawString(font, label, uStart, row.y(), 0, false);
            Component text = zone.getType() instanceof MineEntrance ? MineEntrance.label(setting.id(), value) : Component.literal(Integer.toString(value));
            int x = uStart + (LedgerScreen.CONTENT_WIDTH - font.width(text)) / 2;
            guiGraphics.drawString(font, text, x, row.y() + LINE_HEIGHT + (BUTTON_SIZE - font.lineHeight) / 2, 0, false);
        }
    }

    private record SettingRow(UUID zoneId, ZoneSetting setting, int y, Button minus, Button plus) {}
}
