package org.sosly.villagetale.gui.components;

import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class RepeatingButton extends Button {
    private static final int INITIAL_DELAY_TICKS = SharedConstants.TICKS_PER_SECOND / 2;
    private static final int RELEASED = -1;
    private int ticksUntilRepeat = RELEASED;

    public RepeatingButton(int x, int y, int size, Component message, OnPress onPress) {
        super(x, y, size, size, message, onPress, DEFAULT_NARRATION);
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        ticksUntilRepeat = INITIAL_DELAY_TICKS;
        super.onClick(mouseX, mouseY);
    }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        ticksUntilRepeat = RELEASED;
    }

    public void tick() {
        if (ticksUntilRepeat == RELEASED) {
            return;
        }
        if (!active || !visible || !isHovered() || !isFocused()) {
            ticksUntilRepeat = RELEASED;
            return;
        }
        if (ticksUntilRepeat > 0) {
            ticksUntilRepeat--;
        }
        if (ticksUntilRepeat == 0) {
            onPress();
        }
    }

    @Override
    public boolean isHoveredOrFocused() {
        return isHovered() || (isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard());
    }
}
