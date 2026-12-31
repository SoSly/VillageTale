package org.sosly.villagetale.gui.components;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class CompactCheckbox extends AbstractButton {
    private static final ResourceLocation OFF = ResourceLocation.withDefaultNamespace("widget/checkbox");
    private static final ResourceLocation OFF_FOCUSED = ResourceLocation.withDefaultNamespace("widget/checkbox_highlighted");
    private static final ResourceLocation ON = ResourceLocation.withDefaultNamespace("widget/checkbox_selected");
    private static final ResourceLocation ON_FOCUSED = ResourceLocation.withDefaultNamespace("widget/checkbox_selected_highlighted");
    private static final int CHECKBOX_SIZE = 8;
    private static final int TEXT_COLOR = 0x3F3F3F;
    private static final int DISABLED_TEXT_COLOR = 0x7F7F7F;
    private boolean selected;

    public CompactCheckbox(int x, int y, int width, Component message, boolean selected) {
        super(x, y, width, CHECKBOX_SIZE, message);
        this.selected = selected;
    }

    @Override
    public void onPress() {
        this.selected = !this.selected;
    }

    public boolean selected() {
        return this.selected;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    @Override
    public void updateWidgetNarration(NarrationElementOutput narration) {
        narration.add(NarratedElementType.TITLE, this.createNarrationMessage());
        if (this.active) {
            if (this.isFocused()) {
                narration.add(NarratedElementType.USAGE, Component.translatable("narration.checkbox.usage.focused"));
            } else {
                narration.add(NarratedElementType.USAGE, Component.translatable("narration.checkbox.usage.hovered"));
            }
        }
    }

    @Override
    public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        RenderSystem.enableDepthTest();
        Font font = minecraft.font;

        guiGraphics.setColor(1.0F, 1.0F, 1.0F, this.active ? this.alpha : this.alpha * 0.5F);
        RenderSystem.enableBlend();

        guiGraphics.pose().pushPose();
        guiGraphics.pose().scale(0.4F, 0.4F, 1.0F);

        float scaledX = this.getX() * 2.5F;
        float scaledY = this.getY() * 2.5F;

        ResourceLocation sprite = selected ? ON : OFF;
        if (isFocused()) {
            sprite = selected ? ON_FOCUSED : OFF_FOCUSED;
        }
        guiGraphics.blitSprite(sprite, (int) scaledX, (int) scaledY, 20, 20);

        guiGraphics.pose().popPose();
        guiGraphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);

        int textX = this.getX() + CHECKBOX_SIZE + 4;
        int textY = this.getY() + (CHECKBOX_SIZE - 8) / 2;
        int color = this.active ? TEXT_COLOR : DISABLED_TEXT_COLOR;
        guiGraphics.drawString(font, this.getMessage(), textX, textY, color | Mth.ceil(this.alpha * 255.0F) << 24, false);
    }
}
