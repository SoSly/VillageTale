package org.sosly.villagetale.gui.ledger;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;
import org.sosly.villagetale.gui.components.NoShadowEditBox;
import org.sosly.villagetale.gui.ledger.LedgerArt.ActionIcon;
import org.sosly.villagetale.gui.ledger.LedgerMenu.Choice;

import static org.sosly.villagetale.gui.ledger.LedgerArt.BLUE;
import static org.sosly.villagetale.gui.ledger.LedgerArt.FAINT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.FOOT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.HEIGHT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.INK;
import static org.sosly.villagetale.gui.ledger.LedgerArt.LEFT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.RED;
import static org.sosly.villagetale.gui.ledger.LedgerArt.RIGHT;
import static org.sosly.villagetale.gui.ledger.LedgerArt.ROW;
import static org.sosly.villagetale.gui.ledger.LedgerArt.TOP;
import static org.sosly.villagetale.gui.ledger.LedgerArt.WIDTH;

abstract class LedgerSheet extends Screen {
    static final int HEADER = 19;
    private static final int LINE_WIDTH = 179;
    private static final int PAIRED_LINE_WIDTH = 155;
    private final List<Consumer<GuiGraphics>> writing = new ArrayList<>();
    private int lineWidth;
    private NoShadowEditBox field;
    private String original;
    private Consumer<String> save;
    private LedgerMenu menu;
    private String tooltip;
    private int mouseX;
    private int mouseY;
    private int left;
    private int top;
    private float scale;
    private boolean dirty;
    private int heldTicks;
    private Control held;
    private long pointer;
    private boolean pointing;

    LedgerSheet() {
        super(Component.translatable("item.villagetale.ledger"));
    }

    static String tr(String key, Object... args) {
        return Component.translatable("villagetale.ledger." + key, args).getString();
    }

    abstract void layout();

    @Override
    protected void init() {
        scale = Math.min(1F, Math.min((float) width / WIDTH, (float) height / HEIGHT));
        left = Math.round((width - WIDTH * scale) / 2);
        top = Math.round((height - HEIGHT * scale) / 2);
        held = null;
        rebuild();
    }

    final void refresh() {
        dirty = true;
    }

    final void navigate() {
        commit();
        field = null;
        held = null;
        menu = null;
        refresh();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1F, 0.5F));
    }

    private void rebuild() {
        GuiEventListener focused = getFocused();
        setFocused(null);
        clearWidgets();
        writing.clear();
        lineWidth = LINE_WIDTH;
        dirty = false;
        menu = null;
        layout();
        if (focused == field && field != null) {
            setFocused(field);
        } else if (focused instanceof Control old) {
            children().stream().filter(child -> child instanceof Control next && next.getX() == old.getX()
                    && next.getY() == old.getY() && next.active).findFirst().ifPresent(this::setFocused);
        }
        if (held != null) {
            held = getFocused() instanceof Control next && next.repeat && next.getMessage().equals(held.getMessage()) ? next : null;
        }
    }

    final void draw(Consumer<GuiGraphics> content) {
        writing.add(content);
    }

    final void text(GuiGraphics graphics, String value, int x, int y, int width, int color) {
        String shown = value;
        if (font.width(value) > width) {
            shown = font.plainSubstrByWidth(value, Math.max(0, width - font.width("..."))) + "...";
            if (mouseX >= x - 4 && mouseX < x + width + 4 && mouseY >= y - 4 && mouseY < y + 12) {
                tooltip = value;
            }
        }
        graphics.drawString(font, shown, x, y, color, false);
    }

    final void fit(GuiGraphics graphics, String value, int x, int y, int width, int color) {
        float factor = Math.max(.8F, Math.min(1F, (float) width / Math.max(1, font.width(value))));
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(factor, 1, 1);
        graphics.drawString(font, font.plainSubstrByWidth(value, Math.round(width / factor)), 0, 0, color, false);
        graphics.pose().popPose();
        if (font.width(value) * factor > width && mouseX >= x && mouseX < x + width && mouseY >= y - 4 && mouseY < y + 12) {
            tooltip = value;
        }
    }

    final void label(String value, int x, int y, int width, int color) {
        draw(graphics -> text(graphics, value, x + 5, y + 4, width - 10, color));
    }

    record Action(String label, ActionIcon icon, Runnable press) {}

    final void actions(Action... actions) {
        if (actions.length == 0) {
            return;
        }
        lineWidth = actions.length > 1 ? PAIRED_LINE_WIDTH : LINE_WIDTH;
        int gap = 5;
        int limit = (RIGHT - LEFT - lineWidth) / actions.length - gap;
        int right = RIGHT;
        for (int i = actions.length - 1; i >= 0; i--) {
            Action action = actions[i];
            int indent = action.icon() == null ? 2 : 14;
            int labelWidth = font.width(action.label());
            int width = Math.min(limit, indent + labelWidth + 2);
            int x = right - width;
            int ink = action.icon() == ActionIcon.DELETE ? RED : BLUE;
            Control button = control(x, HEADER, width, ROW, action.label(), action.press(), (graphics, hover) -> {
                if (action.icon() != null) {
                    action.icon().draw(graphics, x + 2, HEADER + 3, hover);
                }
                fit(graphics, action.label(), x + indent, HEADER + 4, width - indent - 2, ink);
            });
            button.highlight = action.icon() == null;
            button.tip = labelWidth > width - indent - 2;
            button.link = true;
            right = x - gap;
        }
    }

    final void confirm(String prompt, Runnable yes, Runnable no) {
        lineWidth = PAIRED_LINE_WIDTH;
        int x = LEFT + lineWidth + 6;
        draw(graphics -> fit(graphics, prompt, x, HEADER + 4, RIGHT - x - 64, RED));
        confirmationChoice(RIGHT - 60, Component.translatable("gui.yes").getString(), RED, yes);
        confirmationChoice(RIGHT - 30, Component.translatable("gui.no").getString(), BLUE, no);
    }

    private void confirmationChoice(int x, String label, int ink, Runnable press) {
        Control choice = control(x, HEADER, 30, ROW, label, press,
                (graphics, hover) -> fit(graphics, label, x + 4, HEADER + 4, 22, ink));
        choice.tip = font.width(label) > 22;
    }

    final void table(int[] columns, boolean headings) {
        draw(graphics -> LedgerArt.table(graphics, columns, headings));
    }

    final void headings(Register register, int[] columns, String... keys) {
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

    final <T extends Comparable<T>> Register.Results<T> register(Register register, List<Register.Row<T>> rows, String noun) {
        Register.Results<T> results = register.select(rows);
        if (results.total() == 0) {
            label(tr(register.attention() && register.query().isBlank() ? "no_attention" : "no_matches"), LEFT, TOP + ROW, 320, FAINT);
        }
        footer(results.page(), results.pages(), tr(noun + (results.total() == 1 ? "_single" : "_total"), results.total()), page -> {
            register.turn(page);
            navigate();
        });
        return results;
    }

    final void fact(int row, String key, String value) {
        int y = TOP + row * ROW;
        label(key, LEFT, y, 118, INK);
        label(value, LEFT + 118, y, 202, INK);
    }

    final void name(String value, Consumer<String> onSave) {
        writingLine(value, tr("name"), onSave, null);
    }

    final void filter(String prompt, Register register) {
        writingLine(register.query(), prompt, null, value -> {
            register.search(value);
            refresh();
        });
        draw(graphics -> LedgerArt.sprite(graphics, LEFT + 3, 23, 110, 144, 8, 8));
        if (!register.query().isEmpty()) {
            int clear = LEFT + lineWidth - 18;
            control(clear, 18, 18, 18, tr("clear"), () -> field.setValue(""),
                    (graphics, hover) -> LedgerArt.sprite(graphics, clear + 3, 21, 110, 130, 12, 12));
        }
    }

    private void writingLine(String value, String prompt, Consumer<String> onSave, Consumer<String> onChange) {
        save = onSave;
        if (field == null) {
            int indent = onChange == null ? 4 : 15;
            field = new NoShadowEditBox(font, LEFT + indent, 23, onChange == null ? lineWidth - 8 : 145, 10, Component.literal(prompt));
            field.setMaxLength(onChange == null ? 64 : 128);
            field.setTextColor(BLUE);
            field.setValue(value);
            field.moveCursorToStart(false);
            original = value;
            if (onChange != null) {
                field.setResponder(onChange);
            }
        } else if (onSave != null && field.getValue().equals(original) && !original.equals(value)) {
            original = value;
            field.setValue(value);
            field.moveCursorToStart(false);
        }
        if (onChange != null) {
            field.setWidth(lineWidth - 34);
        }
        addRenderableWidget(field);
        draw(graphics -> {
            for (int i = 0; i < lineWidth; i += 6) {
                graphics.fill(LEFT + i, 35, LEFT + i + 3, 36, 0xFF315982);
            }
            if (onChange != null && field.getValue().isEmpty() && !field.isFocused()) {
                text(graphics, prompt, LEFT + 15, 23, field.getWidth(), FAINT);
            }
            if (mouseX >= LEFT && mouseX < LEFT + lineWidth && mouseY >= 18 && mouseY < 36 && font.width(field.getValue()) > field.getWidth()) {
                tooltip = field.getValue();
            }
        });
    }

    private void commit() {
        if (field == null || save == null) {
            return;
        }
        String value = field.getValue().strip();
        if (!value.isBlank() && !value.equals(original)) {
            save.accept(value);
            original = value;
        }
        field.setValue(original);
        field.moveCursorToStart(false);
    }

    @Override
    public void setFocused(GuiEventListener next) {
        if (field != null && field.isFocused() && next != field && !dirty) {
            commit();
        }
        super.setFocused(next);
    }

    final GoalMinimum minimum(int y, String name, Integer amount) {
        return addRenderableWidget(new GoalMinimum(font, y, name, amount));
    }

    final void popup(int left, int top, int width, List<Choice> choices) {
        if (!choices.isEmpty()) {
            menu = new LedgerMenu(font, left, top, width, choices);
        }
    }

    final void cell(int x, int y, int width, String value, int ink, Runnable action) {
        control(x, y, width, ROW, value, action, (graphics, hover) -> {
            text(graphics, value, x + 5, y + 4, width - 18, ink);
            LedgerArt.triangle(graphics, x + width - 11, y + 7, hover ? INK : FAINT, false);
        });
    }

    final void tabs(String[] keys, int selected, Consumer<Integer> select) {
        int y = 11;
        for (int i = 0; i < keys.length; i++) {
            int index = i;
            String label = tr(keys[i]);
            int available = (HEIGHT - 11 - y) / (keys.length - i) - 2;
            int height = Math.min(Math.min(77, available), font.width(label) + 10);
            int top = y;
            if (index == selected) {
                draw(graphics -> LedgerArt.book(graphics, selected));
            }
            draw(graphics -> LedgerArt.tab(graphics, font, index, selected, top, height, label));
            int start = index == selected ? 363 : 369;
            Control tab = control(start, top, 390 - start, height, label, () -> select.accept(index), (graphics, hover) -> { });
            tab.highlight = false;
            tab.tip = true;
            y += height + 2;
        }
    }

    final void footer(int page, int pages, String summary, Consumer<Integer> turn) {
        int space = pages > 1 ? 104 : 156;
        int w = Math.min(font.width(summary), space);
        draw(graphics -> text(graphics, summary, RIGHT - w - 4, FOOT + 4, space, FAINT));
        if (pages < 2) {
            return;
        }
        String count = tr("page", page + 1, pages);
        int half = Math.min(26, (font.width(count) + 1) / 2);
        draw(graphics -> fit(graphics, count, 196 - half, FOOT + 4, half * 2, INK));
        arrow(196 - half - 24, page > 0, false, () -> turn.accept(page - 1));
        arrow(196 + half + 2, page + 1 < pages, true, () -> turn.accept(page + 1));
    }

    private void arrow(int x, boolean active, boolean forward, Runnable action) {
        Control arrow = control(x, FOOT, 22, ROW, tr(forward ? "next" : "previous"), action, (graphics, hover) -> {
            graphics.setColor(1, 1, 1, active ? 1 : .35F);
            LedgerArt.sprite(graphics, x + 2, FOOT + 3, hover ? 18 : 0, forward ? 130 : 140, 18, 10);
            graphics.setColor(1, 1, 1, 1);
        });
        arrow.active = active;
        arrow.tip = true;
    }

    final void back(Runnable action) {
        String label = Component.translatable("villagetale.gui.back").getString();
        control(LEFT, FOOT, Math.min(100, 26 + font.width(label)), ROW, label, action, (graphics, hover) -> {
            LedgerArt.sprite(graphics, LEFT + 4, FOOT + 3, hover ? 50 : 36, 130, 14, 10);
            text(graphics, label, LEFT + 22, FOOT + 4, 78, hover ? BLUE : INK);
        });
    }

    final Control control(int x, int y, int width, int height, String label, Runnable action, Paint paint) {
        return addRenderableWidget(new Control(x, y, width, height, label, action, paint));
    }

    @FunctionalInterface
    interface Paint {
        void draw(GuiGraphics graphics, boolean hover);
    }

    final class Control extends Button {
        private final Paint paint;
        boolean repeat;
        boolean tip;
        boolean highlight = true;
        boolean link;

        Control(int x, int y, int width, int height, String label, Runnable action, Paint paint) {
            super(x, y, width, height, Component.literal(label), button -> action.run(), DEFAULT_NARRATION);
            this.paint = paint;
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int x, int y, float partialTick) {
            boolean focus = isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
            boolean hover = active && menu == null && (isHovered() || focus);
            if (hover && highlight) {
                graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), 0x1638261E);
            }
            paint.draw(graphics, hover);
            if (!active) {
                graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), 0x89FFF9EE);
            }
            if (hover && focus) {
                graphics.renderOutline(getX(), getY(), getWidth(), getHeight(), 0xFF426896);
            }
            if (hover && tip) {
                tooltip = getMessage().getString();
            }
        }

        @Override
        public void onClick(double x, double y) {
            if (repeat) {
                held = this;
                heldTicks = 0;
            }
            super.onClick(x, y);
        }

        @Override
        public void playDownSound(SoundManager manager) {}
    }

    @Override
    public void render(GuiGraphics graphics, int x, int y, float partialTick) {
        if (dirty) {
            rebuild();
        }
        mouseX = local(x, left);
        mouseY = local(y, top);
        tooltip = null;
        super.renderBackground(graphics, x, y, partialTick);
        graphics.pose().pushPose();
        graphics.pose().translate(left, top, 0);
        graphics.pose().scale(scale, scale, 1);
        super.render(graphics, mouseX, mouseY, partialTick);
        updatePointer(menu == null && children().stream().anyMatch(child -> child instanceof Control button && button.link && button.isHovered()));
        if (menu != null) {
            tooltip = null;
            graphics.pose().translate(0, 0, 100);
            menu.render(this, graphics, mouseX, mouseY);
        }
        graphics.pose().popPose();
        if (tooltip != null) {
            graphics.renderTooltip(font, font.split(Component.literal(tooltip), Math.min(width - 20, 240)), x, y);
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int x, int y, float partialTick) {
        RenderSystem.enableBlend();
        writing.forEach(content -> content.accept(graphics));
    }

    private void updatePointer(boolean show) {
        if (show == pointing) {
            return;
        }
        pointing = show;
        if (show && pointer == 0) {
            pointer = GLFW.glfwCreateStandardCursor(GLFW.GLFW_HAND_CURSOR);
        }
        GLFW.glfwSetCursor(minecraft.getWindow().getWindow(), show ? pointer : 0);
    }

    @Override
    public void removed() {
        held = null;
        updatePointer(false);
        if (pointer != 0) {
            GLFW.glfwDestroyCursor(pointer);
            pointer = 0;
        }
        super.removed();
    }

    private int local(double value, int offset) {
        return (int) Math.floor((value - offset) / scale);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        int mx = local(x, left);
        int my = local(y, top);
        if (menu != null) {
            LedgerMenu current = menu;
            menu = null;
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                current.click(mx, my);
            }
            return true;
        }
        if (getFocused() instanceof GoalMinimum minimum && !minimum.isMouseOver(mx, my)) {
            setFocused(null);
        }
        if (field != null && my >= 18 && my < 36 && mx >= LEFT && mx < LEFT + (save == null ? lineWidth - 18 : lineWidth)) {
            mx = Math.max(field.getX(), Math.min(field.getX() + field.getWidth() - 1, mx));
            my = field.getY();
        } else if (field != null && field.isFocused()) {
            setFocused(null);
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        held = null;
        return super.mouseReleased(local(x, left), local(y, top), button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (held != null && !held.isMouseOver(local(x, left), local(y, top))) {
            held = null;
        }
        return super.mouseDragged(local(x, left), local(y, top), button, dx / scale, dy / scale);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double delta) {
        if (menu != null) {
            menu.scroll((int) -Math.signum(delta));
            return true;
        }
        return super.mouseScrolled(local(x, left), local(y, top), horizontal, delta);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (menu != null) {
            if (menu.key(key)) {
                menu = null;
            }
            return true;
        }
        if (getFocused() instanceof NoShadowEditBox focused) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                if (focused instanceof GoalMinimum minimum) {
                    minimum.cancel();
                } else {
                    focused.setValue(save == null ? "" : original);
                }
                setFocused(null);
                return true;
            }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                setFocused(null);
                return true;
            }
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public void tick() {
        if (field != null) {
            field.tick();
        }
        if (getFocused() instanceof GoalMinimum minimum) {
            minimum.tick();
        }
        if (held == null) {
            return;
        }
        if (!minecraft.isWindowActive() || !held.active || !held.isFocused() || !held.isMouseOver(mouseX, mouseY)) {
            held = null;
        } else if (++heldTicks >= 10) {
            held.onPress();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
