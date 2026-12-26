package org.sosly.villagetale.gui.components;

import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

class RepeatingButtonTest {
    private int presses;
    private final RepeatingButton button = spy(new RepeatingButton(0, 0, 12, Component.literal("+"), b -> presses++));

    @Test
    void clickIsImmediateThenRepeatsEveryTickAfterHalfASecond() {
        when(button.isHovered()).thenReturn(true);
        button.onClick(1, 1);
        button.setFocused(true);
        assertEquals(1, presses);
        tick(9);
        assertEquals(1, presses);
        tick(1);
        assertEquals(2, presses);
        tick(4);
        assertEquals(6, presses);
        button.onRelease(1, 1);
        tick(20);
        assertEquals(6, presses);
    }

    @Test
    void shortClickDoesNotRepeatAndNextHoldStartsWithFullDelay() {
        when(button.isHovered()).thenReturn(true);
        button.setFocused(true);
        button.onClick(1, 1);
        tick(5);
        button.onRelease(1, 1);
        tick(20);
        assertEquals(1, presses);
        button.onClick(1, 1);
        tick(9);
        assertEquals(2, presses);
        button.active = false;
        tick(5);
        assertEquals(2, presses);
    }

    @Test
    void mouseFocusAloneDoesNotHighlightButKeyboardFocusDoes() {
        try (MockedStatic<Minecraft> client = mockStatic(Minecraft.class)) {
            Minecraft minecraft = mock(Minecraft.class);
            client.when(Minecraft::getInstance).thenReturn(minecraft);
            when(minecraft.getLastInputType()).thenReturn(InputType.MOUSE);
            button.setFocused(true);
            assertFalse(button.isHoveredOrFocused());
            when(minecraft.getLastInputType()).thenReturn(InputType.KEYBOARD_TAB);
            assertTrue(button.isHoveredOrFocused());
        }
    }

    private void tick(int count) {
        for (int i = 0; i < count; i++) {
            button.tick();
        }
    }
}
