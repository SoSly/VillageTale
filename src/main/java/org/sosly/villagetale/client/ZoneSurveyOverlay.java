package org.sosly.villagetale.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.AABB;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.zone.shape.Cylinder;

public final class ZoneSurveyOverlay {
    private ZoneSurveyOverlay() {}

    public static void render(GuiGraphics graphics) {
        ZoneAdjustment adjustment = ZoneCreationManager.getInstance().getAdjustment();
        Minecraft mc = Minecraft.getInstance();
        if (adjustment == null || mc.screen != null || mc.options.hideGui) {
            return;
        }
        int y = draw(graphics, mc.font, dimensions(adjustment.shape()), 8, 0xFFDD77);
        y = draw(graphics, mc.font, Component.translatable("villagetale.survey.adjust"), y, 0xFFFFFF);
        Component controls = Component.translatable("villagetale.survey.confirm",
                mc.options.keyUse.getTranslatedKeyMessage(), mc.options.keyShift.getTranslatedKeyMessage());
        draw(graphics, mc.font, controls, y, 0xFFFFFF);
    }

    private static Component dimensions(IZoneShape shape) {
        if (shape instanceof Cylinder cylinder) {
            return Component.translatable("villagetale.survey.cylinder", cylinder.getRadius(), cylinder.getHeight());
        }
        AABB bounds = shape.getBounds();
        return Component.translatable("villagetale.survey.box", (int) bounds.getXsize(), (int) bounds.getYsize(), (int) bounds.getZsize());
    }

    private static int draw(GuiGraphics graphics, Font font, Component message, int y, int color) {
        for (FormattedCharSequence line : font.split(message, graphics.guiWidth() - 16)) {
            graphics.drawCenteredString(font, line, graphics.guiWidth() / 2, y, color);
            y += font.lineHeight + 2;
        }
        return y;
    }
}
