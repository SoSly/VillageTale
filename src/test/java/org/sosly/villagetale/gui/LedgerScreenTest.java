package org.sosly.villagetale.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.sosly.villagetale.gui.components.LedgerIconButton;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;

class LedgerScreenTest {
    private final LedgerScreen screen = new LedgerScreen(Component.empty());
    private MockedStatic<Minecraft> client;
    private int presses;

    @BeforeEach
    void setUp() {
        client = mockStatic(Minecraft.class);
        client.when(Minecraft::getInstance).thenReturn(mock(Minecraft.class));
    }

    @AfterEach
    void tearDown() {
        client.close();
    }

    @Test
    void clickingSaveCannotRefocusTheRemovedButton() {
        Button save = screen.pAddRenderableWidget(silentButton(button -> {
            presses++;
            screen.pRemoveWidget(button);
        }));

        assertTrue(screen.mouseClicked(1, 1, 0));
        screen.keyPressed(GLFW_KEY_ENTER, 0, 0);
        screen.keyPressed(GLFW_KEY_SPACE, 0, 0);

        assertEquals(1, presses);
        assertNull(screen.getFocused());
        assertFalse(save.isFocused());
    }

    @Test
    void removingFocusedWidgetAllowsKeyboardNavigationToRemainingButton() {
        Button removed = screen.pAddWidget(silentButton(b -> presses++));
        Button remaining = screen.pAddRenderableWidget(silentButton(b -> presses++));
        screen.setFocused(removed);
        screen.pRemoveWidget(removed);

        assertNull(screen.getFocused());
        assertFalse(removed.isFocused());
        screen.nextFocusPath(new FocusNavigationEvent.TabNavigation(true)).applyFocus(true);
        assertSame(remaining, screen.getFocused());
        assertTrue(screen.keyPressed(GLFW_KEY_ENTER, 0, 0));
        assertTrue(screen.keyPressed(GLFW_KEY_SPACE, 0, 0));
        assertEquals(2, presses);
    }

    @Test
    void removingIndependentlyFocusedWidgetPreservesScreenFocusOnOtherPage() {
        Button remaining = screen.pAddWidget(silentButton(b -> presses++));
        Button removed = screen.pAddWidget(silentButton(b -> presses++));
        screen.setFocused(remaining);
        removed.setFocused(true);

        screen.pRemoveWidget(removed);

        assertFalse(removed.isFocused());
        assertSame(remaining, screen.getFocused());
        assertTrue(remaining.isFocused());
    }

    private Button silentButton(Button.OnPress onPress) {
        Button button = spy(LedgerIconButton.commit(0, 0, onPress, Component.literal("Save")));
        doNothing().when(button).playDownSound(null);
        return button;
    }
}
