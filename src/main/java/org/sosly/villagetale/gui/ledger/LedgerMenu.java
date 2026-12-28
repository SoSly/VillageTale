package org.sosly.villagetale.gui.ledger;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import static org.sosly.villagetale.gui.ledger.LedgerArt.BLUE;
import static org.sosly.villagetale.gui.ledger.LedgerArt.FAINT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.INK;
import static org.sosly.villagetale.gui.ledger.LedgerArt.LEFT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.RIGHT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.ROW;
import static org.sosly.villagetale.gui.ledger.LedgerArt.WASH;

final class LedgerMenu {
    record Choice(String label, boolean selected, Runnable action) {}

    private final List<Choice> choices;
    private final int x;
    private final int y;
    private final int width;
    private final int visible;
    private int first;
    private int focus;

    LedgerMenu(Font font, int left, int top, int cellWidth, List<Choice> choices) {
        this.choices = choices;
        visible = Math.min(8, choices.size());
        int longest = choices.stream().mapToInt(choice -> font.width(choice.label())).max().orElse(0);
        width = Math.min(200, Math.max(cellWidth, longest + 16));
        int height = visible * ROW;
        int anchor = left;
        int start = top + ROW;
        if (start + height > 238) {
            start = top - height;
            if (start < 16) {
                anchor = left + cellWidth + width <= RIGHT ? left + cellWidth : left - width;
                start = Mth.clamp(top - height / 2, 16, 238 - height);
            }
        }
        x = Mth.clamp(anchor, LEFT, RIGHT - width);
        y = start;
        for (int i = 0; i < choices.size(); i++) {
            if (choices.get(i).selected()) {
                focus = i;
                break;
            }
        }
        scroll(focus - visible / 2);
    }

    void scroll(int amount) {
        first = Mth.clamp(first + amount, 0, choices.size() - visible);
        focus = Mth.clamp(focus, first, first + visible - 1);
    }

    private int index(int mouseX, int mouseY) {
        if (mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + visible * ROW) {
            return -1;
        }
        return first + (mouseY - y) / ROW;
    }

    void click(int mouseX, int mouseY) {
        int hit = index(mouseX, mouseY);
        if (hit >= 0) {
            choose(hit);
        }
    }

    void choose(int index) {
        Choice choice = choices.get(index);
        if (choice.action() != null && !choice.selected()) {
            choice.action().run();
        }
    }

    boolean key(int key) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_SPACE) {
            choose(focus);
            return true;
        }
        int step = switch (key) {
            case GLFW.GLFW_KEY_UP -> -1;
            case GLFW.GLFW_KEY_DOWN -> 1;
            case GLFW.GLFW_KEY_PAGE_UP -> -visible;
            case GLFW.GLFW_KEY_PAGE_DOWN -> visible;
            default -> 0;
        };
        focus = Mth.clamp(focus + step, 0, choices.size() - 1);
        first = Mth.clamp(first, focus - visible + 1, focus);
        return false;
    }

    void render(LedgerSheet sheet, GuiGraphics graphics, int mouseX, int mouseY) {
        int bottom = y + visible * ROW;
        graphics.fill(x, y, x + width + 3, bottom + 3, 0x5738261E);
        graphics.fill(x - 1, y - 1, x + width + 1, bottom + 1, 0xFF956339);
        graphics.fill(x, y, x + width, bottom, 0xFFFFF8EB);
        int hover = index(mouseX, mouseY);
        for (int i = 0; i < visible; i++) {
            int top = y + i * ROW;
            Choice choice = choices.get(first + i);
            if (choice.selected()) {
                graphics.fill(x, top, x + width, top + ROW, WASH);
            }
            if ((hover < 0 ? focus : hover) == i + first) {
                graphics.fill(x, top, x + width, top + ROW, 0x1838261E);
            }
            int ink = choice.action() == null ? FAINT : choice.selected() ? BLUE : INK;
            sheet.text(graphics, choice.label(), x + 5, top + 4, width - 12, ink);
        }
        if (visible < choices.size()) {
            int unit = ROW * visible;
            int start = y + first * unit / choices.size();
            graphics.fill(x + width - 3, start, x + width - 1, start + Math.max(2, visible * unit / choices.size()), 0xFF967D5F);
        }
    }
}
