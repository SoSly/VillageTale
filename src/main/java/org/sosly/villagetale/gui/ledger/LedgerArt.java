package org.sosly.villagetale.gui.ledger;

import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.sosly.villagetale.VillageTale;

final class LedgerArt {
    static final int WIDTH = 408;
    static final int HEIGHT = 260;
    static final int LEFT = 36;
    static final int RIGHT = 356;
    static final int TOP = 44;
    static final int FOOT = 222;
    static final int ROW = 16;
    static final int INK = 0x38261E;
    static final int BLUE = 0x1C4373;
    static final int RED = 0xA4412D;
    static final int FAINT = 0x77573B;
    static final int WASH = 0x4297C7F4;
    private static final ResourceLocation CONTROLS = texture("controls");
    private static final ResourceLocation ACTIONS = texture("actions");
    private static final int CONTROLS_WIDTH = 168;
    private static final ResourceLocation[] BOOKS = {texture("village"), texture("people"), texture("places"), texture("goals")};

    private LedgerArt() {}

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "textures/gui/ledger/" + name + ".png");
    }

    static void book(GuiGraphics graphics, int section) {
        graphics.blit(BOOKS[section], 0, 0, 0, 0, WIDTH, HEIGHT, WIDTH, HEIGHT);
    }

    static void tab(GuiGraphics graphics, Font font, int index, int section, int y, int height, String label) {
        int layer = Integer.compare(index, section) + 1;
        int trim = switch (layer) {
            case 0 -> 19;
            case 1 -> 4;
            default -> 10;
        };
        int h = index == 0 ? 42 : 43;
        int u = index * 42 + trim;
        int v = layer * h;
        int x = 359 + trim;
        int w = 31 - trim;
        sprite(graphics, x, y, u, v, w, 4);
        graphics.blit(CONTROLS, x, y + 4, w, height - 8, u, v + 4, w, h - 8, CONTROLS_WIDTH, 160);
        sprite(graphics, x, y + height - 4, u, v + h - 4, w, 4);
        graphics.pose().pushPose();
        graphics.pose().translate(383, y + 5, 0);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(90));
        graphics.drawString(font, font.plainSubstrByWidth(label, height - 10), 0, 0, 0, false);
        graphics.pose().popPose();
    }

    static void sprite(GuiGraphics graphics, int x, int y, int u, int v, int width, int height) {
        graphics.blit(CONTROLS, x, y, u, v, width, height, CONTROLS_WIDTH, 160);
    }

    enum ActionIcon {
        ADD, REPLAN, DELETE;

        void draw(GuiGraphics graphics, int x, int y, boolean hover) {
            int u = ordinal() * 18 + (hover ? 9 : 0);
            graphics.blit(ACTIONS, x, y, u, 0, 9, 9, 54, 9);
        }
    }

    static void checkbox(GuiGraphics graphics, int x, int y, boolean selected) {
        graphics.fill(x, y, x + 9, y + 9, 0xFF7A5234);
        graphics.fill(x + 1, y + 1, x + 8, y + 8, 0xFFC6A16D);
        graphics.fill(x + 2, y + 2, x + 7, y + 7, 0xFFFFF8DD);
        if (selected) {
            sprite(graphics, x + 2, y - 1, 100, 130, 9, 8);
        }
    }

    static void triangle(GuiGraphics graphics, int x, int y, int color, boolean up) {
        for (int i = 0; i < 3; i++) {
            int dy = y + (up ? 2 - i : i);
            graphics.fill(x + i, dy, x + 6 - i, dy + 1, color | 0xFF000000);
        }
    }

    static void table(GuiGraphics graphics, int[] columns, boolean headings) {
        if (headings) {
            graphics.fill(LEFT, TOP, RIGHT, TOP + ROW, WASH);
        }
        for (int i = 0; i <= 11; i++) {
            int y = TOP + i * ROW;
            int color = i == 0 || i == 11 ? 0x999D5B36 : 0x459D6B43;
            graphics.fill(LEFT, y, RIGHT, y + 1, headings && i <= 1 ? 0x88315982 : color);
        }
        for (int i = 1; i < columns.length - 1; i++) {
            graphics.fill(columns[i], TOP, columns[i] + 1, TOP + 11 * ROW, 0x55AD7458);
        }
    }
}
