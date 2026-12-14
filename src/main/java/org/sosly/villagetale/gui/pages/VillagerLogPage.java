package org.sosly.villagetale.gui.pages;

import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.sosly.villagetale.gui.LedgerScreen;
import org.sosly.villagetale.gui.components.LedgerIconButton;

public class VillagerLogPage extends AbstractLedgerPage {
    private static final int LIST_TOP = 28;
    private static final int LIST_BOTTOM = 145;
    private static final int SCROLLBAR_WIDTH = 6;
    private static final int CONTINUATION_INDENT = 6;
    private static final float ENTRY_TEXT_SCALE = 0.9F;

    private final List<Component> events;
    private final VillagerStatsPage statsPage;

    public VillagerLogPage(LedgerScreen screen, UUID villageId, List<Component> events, VillagerStatsPage statsPage) {
        super(screen, villageId);
        this.events = events;
        this.statsPage = statsPage;
    }

    @Override
    public void attach(int uStart, int vStart) {
        super.attach(uStart, vStart);
        if (!events.isEmpty()) {
            addRenderableWidget(new LogList());
        }
        addRenderableWidget(LedgerIconButton.back(uStart + (LedgerScreen.CONTENT_WIDTH - 14) / 2, vStart + 153,
            button -> screen.setRightPage(statsPage), Component.translatable("villagetale.gui.back")));
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        guiGraphics.drawString(font, Component.translatable("villagetale.gui.villager_log.title"), uStart, vStart + 16, 0, false);
        if (events.isEmpty()) {
            Component empty = Component.translatable("villagetale.gui.villager_log.empty");
            guiGraphics.drawWordWrap(font, empty, uStart, vStart + LIST_TOP, LedgerScreen.CONTENT_WIDTH, 0x3F3F3F);
        }
    }

    private class LogList extends ObjectSelectionList<LogLine> {
        LogList() {
            super(screen.getMinecraft(), LedgerScreen.CONTENT_WIDTH, LIST_BOTTOM - LIST_TOP,
                vStart + LIST_TOP, vStart + LIST_BOTTOM, Math.round((font.lineHeight + 2) * ENTRY_TEXT_SCALE));
            setLeftPos(uStart);
            setRenderBackground(false);
            setRenderTopAndBottom(false);
            setRenderSelection(false);

            int wrapWidth = (int) ((getRowWidth() - SCROLLBAR_WIDTH - 4 - CONTINUATION_INDENT) / ENTRY_TEXT_SCALE);
            for (Component event : events) {
                List<FormattedText> lines = font.getSplitter().splitLines(event, wrapWidth, Style.EMPTY);
                for (int i = 0; i < lines.size(); i++) {
                    addEntry(new LogLine(lines.get(i), i == 0 ? 0 : CONTINUATION_INDENT));
                }
            }
        }

        @Override
        public int getRowWidth() {
            return LedgerScreen.CONTENT_WIDTH;
        }

        @Override
        protected int getScrollbarPosition() {
            return getRowLeft() + getRowWidth() - SCROLLBAR_WIDTH;
        }
    }

    private class LogLine extends ObjectSelectionList.Entry<LogLine> {
        private final FormattedCharSequence visualOrder;
        private final Component narration;
        private final int indent;

        LogLine(FormattedText line, int indent) {
            this.visualOrder = Language.getInstance().getVisualOrder(line);
            this.narration = Component.literal(line.getString());
            this.indent = indent;
        }

        @Override
        public void render(GuiGraphics guiGraphics, int index, int top, int left, int width, int height,
                           int mouseX, int mouseY, boolean hovering, float partialTick) {
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(left + indent, top, 0);
            guiGraphics.pose().scale(ENTRY_TEXT_SCALE, ENTRY_TEXT_SCALE, 1.0F);
            guiGraphics.drawString(font, visualOrder, 0, 0, 0x3F3F3F, false);
            guiGraphics.pose().popPose();
        }

        @Override
        public Component getNarration() {
            return narration;
        }
    }
}
