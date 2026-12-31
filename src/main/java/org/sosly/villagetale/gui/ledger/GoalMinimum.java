package org.sosly.villagetale.gui.ledger;

import java.util.function.IntConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.sosly.villagetale.gui.components.NoShadowEditBox;

import static org.sosly.villagetale.gui.ledger.LedgerArt.BLUE;
import static org.sosly.villagetale.gui.ledger.LedgerArt.LEFT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.RIGHT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.ROW;

final class GoalMinimum extends NoShadowEditBox {
    static final int COLUMN = 260;
    private final Font font;
    private String original;
    private IntConsumer commit;

    GoalMinimum(Font font, int y, String name, Integer amount) {
        super(font, COLUMN + 8, y + 4, 64, 10, Component.translatable("villagetale.ledger.goal_amount", name));
        this.font = font;
        original = amount == null ? "" : amount.toString();
        setValue(original);
        setTextColor(BLUE);
        setFilter(GoalMinimum::valid);
    }

    static boolean valid(String text) {
        return text.isEmpty() || text.length() <= 10 && text.chars().allMatch(c -> c >= '0' && c <= '9')
                && Long.parseLong(text) <= Integer.MAX_VALUE;
    }

    void onCommit(IntConsumer change) {
        commit = change;
    }

    @Override
    public void setFocused(boolean focused) {
        if (isFocused() && !focused) {
            finish();
        }
        if (!isFocused() && focused) {
            original = getValue();
        }
        super.setFocused(focused);
    }

    private void finish() {
        if (getValue().isEmpty() && commit != null) {
            setValue(original);
        }
        if (getValue().isEmpty() || getValue().equals(original)) {
            return;
        }
        int quantity = Integer.parseInt(getValue());
        setValue(Integer.toString(quantity));
        if (commit != null && !getValue().equals(original)) {
            commit.accept(quantity);
        }
    }

    void cancel() {
        setValue(original);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (x < LEFT || x >= RIGHT - 18 || y < getY() - 4 || y >= getY() - 4 + ROW || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return false;
        }
        if (!isFocused()) {
            setFocused(true);
            moveCursorToEnd(false);
            setHighlightPos(0);
            return true;
        }
        return super.mouseClicked(Math.max(getX(), x - indent()), y, button);
    }

    private int indent() {
        return Math.max(0, (45 - font.width(getValue())) / 2);
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!isFocused() && getValue().isEmpty()) {
            return;
        }
        int width = Math.max(45, font.width(getValue()));
        for (int x = getX(); x < getX() + width; x += 6) {
            graphics.fill(x, getY() + 10, x + 3, getY() + 11, 0xBC1C4373);
        }
        int offset = indent();
        graphics.pose().pushPose();
        graphics.pose().translate(offset, 0, 0);
        super.renderWidget(graphics, mouseX - offset, mouseY, partialTick);
        graphics.pose().popPose();
    }
}
