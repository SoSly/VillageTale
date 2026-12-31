package org.sosly.villagetale.gui.ledger;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;
import org.mockito.MockedStatic;
import org.sosly.villagetale.capability.village.VillageCapability;
import org.sosly.villagetale.gui.components.NoShadowEditBox;
import org.sosly.villagetale.network.packets.serverbound.UpdateProductionGoals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class GoalRegisterTest {
    private final ResourceLocation bread = ResourceLocation.parse("minecraft:bread");
    private final UUID id = UUID.randomUUID();
    private final VillageCapability village = new VillageCapability();
    private final GoalRegister goals = new GoalRegister();
    private MockedStatic<Minecraft> client;

    @BeforeEach
    void mockClient() {
        Minecraft instance = mock(Minecraft.class);
        when(instance.getSoundManager()).thenReturn(mock(SoundManager.class));
        client = mockStatic(Minecraft.class);
        client.when(Minecraft::getInstance).thenReturn(instance);
    }

    @AfterEach
    void closeClient() {
        client.close();
    }

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void minimumIsANonNegativeIntegerOrBlankWhileEditing() {
        assertTrue(GoalMinimum.valid(""));
        assertTrue(GoalMinimum.valid("0"));
        assertTrue(GoalMinimum.valid("2147483647"));
        assertFalse(GoalMinimum.valid("2147483648"));
        assertFalse(GoalMinimum.valid("-1"));
        assertFalse(GoalMinimum.valid("1.5"));
        assertFalse(GoalMinimum.valid("1234567890123456789"));
    }

    @Test
    void saveBatchesAcrossSearchesAndUnsetIsNotZero() {
        Sheet sheet = new Sheet();
        village.getProduction().add(Map.of(bread, 9));
        sheet.init();
        assertEquals(1, sheet.fields().size());
        sheet.header().onPress();
        sheet.init();
        assertEquals(10, sheet.fields().size());
        assertFalse(sheet.header().active);
        assertTrue(sheet.search("bread").isEmpty());
        sheet.search("golden carrot");
        assertTrue(sheet.mouseClicked(55, 68, 0));
        sheet.charTyped('3', 0);
        sheet.charTyped('2', 0);
        assertTrue(sheet.header().active);
        sheet.search("golden boots").get(0).setValue("0");
        sheet.search("golden apple").get(0).setValue("16");
        assertTrue(sheet.mouseClicked(346, 68, 0));
        assertEquals("32", sheet.search("golden carrot").get(0).getValue());
        try (var packets = mockStatic(UpdateProductionGoals.class)) {
            sheet.header().onPress();
            packets.verify(() -> UpdateProductionGoals.add(id, Map.of(ResourceLocation.parse("minecraft:golden_carrot"), 32,
                    ResourceLocation.parse("minecraft:golden_boots"), 0)));
        }
        assertFalse(goals.adding());
    }

    @Test
    void existingGoalSupportsCancelCommitAndConfirmedDeletion() {
        Sheet sheet = new Sheet();
        village.getProduction().add(Map.of(bread, 9));
        sheet.init();
        try (var packets = mockStatic(UpdateProductionGoals.class)) {
            assertTrue(sheet.mouseClicked(282, 68, 0));
            sheet.charTyped('7', 0);
            sheet.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
            assertEquals("9", sheet.fields().get(0).getValue());
            packets.verifyNoInteractions();
            sheet.mouseClicked(282, 68, 0);
            sheet.charTyped('0', 0);
            sheet.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
            packets.verify(() -> UpdateProductionGoals.edit(id, bread, 0));
            packets.clearInvocations();
            sheet.mouseClicked(346, 68, 0);
            sheet.init();
            sheet.mouseClicked(340, 24, 0);
            sheet.init();
            packets.verifyNoInteractions();
            sheet.mouseClicked(346, 68, 0);
            sheet.init();
            sheet.mouseClicked(304, 24, 0);
            packets.verify(() -> UpdateProductionGoals.remove(id, bread));
        }
    }

    private final class Sheet extends LedgerSheet {
        Sheet() {
            village.setUUID(id);
            minecraft = Minecraft.getInstance();
            font = mock(Font.class);
            when(font.plainSubstrByWidth(anyString(), anyInt())).thenAnswer(returnsFirstArg());
            when(font.plainSubstrByWidth(anyString(), anyInt(), anyBoolean())).thenAnswer(returnsFirstArg());
            width = LedgerArt.WIDTH;
            height = LedgerArt.HEIGHT;
        }

        @Override
        void layout() {
            goals.layout(this, village);
        }

        List<GoalMinimum> fields() {
            return children().stream().filter(GoalMinimum.class::isInstance).map(GoalMinimum.class::cast).toList();
        }

        Button header() {
            return children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(button -> button.getY() == HEADER).findFirst().orElseThrow();
        }

        List<GoalMinimum> search(String query) {
            children().stream().filter(child -> child.getClass() == NoShadowEditBox.class).map(NoShadowEditBox.class::cast)
                    .findFirst().orElseThrow().setValue(query);
            init();
            return fields();
        }
    }
}
