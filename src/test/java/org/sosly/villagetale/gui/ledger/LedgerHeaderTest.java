package org.sosly.villagetale.gui.ledger;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.api.ZoneSetting;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.data.LedgerDetails;
import org.sosly.villagetale.gui.components.NoShadowEditBox;
import org.sosly.villagetale.gui.ledger.LedgerArt.ActionIcon;
import org.sosly.villagetale.network.packets.serverbound.AdjustZoneSetting;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.shape.Point;
import org.sosly.villagetale.zone.type.Smithy;
import org.sosly.villagetale.zone.type.Storage;
import org.sosly.villagetale.zone.type.TownHall;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LedgerHeaderTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void longActionsStayClearOfTheNameAndDeletionStillRequiresConfirmation() {
        IVillageCapability village = mock(IVillageCapability.class);
        Zone zone = new Zone(null, UUID.randomUUID(), village, 1, new Point(BlockPos.ZERO), new Storage());
        zone.setName("Sunflower Pasture");
        ZoneRecord record = new ZoneRecord(zone.getUUID());
        LedgerDetails details = new LedgerDetails(null, null, new CompoundTag());
        Runnable replan = mock(Runnable.class);
        Sheet sheet = new Sheet() {
            @Override
            void layout() {
                record.layout(this, village, zone, details, () -> { }, replan);
            }
        };
        List<Button> actions = sheet.header();
        assertEquals(2, actions.size());
        assertTrue(sheet.fieldEnd() < actions.get(0).getX());
        assertTrue(actions.get(0).getX() + actions.get(0).getWidth() < actions.get(1).getX());
        assertEquals(LedgerArt.RIGHT, actions.get(1).getX() + actions.get(1).getWidth());
        actions.get(0).onPress();
        verify(replan).run();
        actions.get(1).onPress();
        List<Button> confirm = sheet.header();
        assertEquals(Component.translatable("gui.yes").getString(), confirm.get(0).getMessage().getString());
        confirm.get(1).onPress();
        assertEquals(actions.get(0).getMessage(), sheet.header().get(0).getMessage());
        zone.setType(new TownHall());
        assertTrue(sheet.header().isEmpty());
    }

    @Test
    void depositToggleSpansTheRowOnlyForWorkplaces() {
        IVillageCapability village = mock(IVillageCapability.class);
        UUID id = UUID.randomUUID();
        UUID villageId = UUID.randomUUID();
        when(village.getUUID()).thenReturn(villageId);
        Zone zone = new Zone(null, id, village, 1, new Point(BlockPos.ZERO), new Smithy());
        zone.setName("Smithy");
        ZoneRecord record = new ZoneRecord(id);
        LedgerDetails details = mock(LedgerDetails.class);
        when(details.choices(id, "jobs")).thenReturn(List.of(Smithy.ID));
        Sheet sheet = new Sheet() {
            @Override
            void layout() {
                record.layout(this, village, zone, details, () -> { }, () -> { });
            }
        };
        var key = ZoneSetting.DEPOSIT_LOCALLY.id();
        try (var packets = mockStatic(AdjustZoneSetting.class)) {
            Button toggle = sheet.depositToggle().get(0);
            assertEquals(LedgerArt.LEFT, toggle.getX());
            assertEquals(LedgerArt.RIGHT - LedgerArt.LEFT, toggle.getWidth());
            toggle.onPress();
            packets.verify(() -> AdjustZoneSetting.send(villageId, id, key, 1));
            zone.setConfiguration(key, 1);
            sheet.depositToggle().get(0).onPress();
            packets.verify(() -> AdjustZoneSetting.send(villageId, id, key, -1));
        }
        when(details.choices(id, "jobs")).thenReturn(List.of());
        zone.setType(new Storage());
        assertTrue(sheet.depositToggle().isEmpty());
    }

    @Test
    void longAddActionLeavesRoomForFilterAndClearButton() {
        Register register = new Register();
        register.search("Farm");
        Sheet sheet = new Sheet() {
            @Override
            void layout() {
                actions(new Action("Add a new zone", ActionIcon.ADD, () -> { }));
                filter("Find a zone", register);
            }
        };
        List<Button> buttons = sheet.header();
        assertEquals(2, buttons.size());
        assertTrue(sheet.fieldEnd() < buttons.get(0).getX());
        assertTrue(buttons.get(0).getX() + buttons.get(0).getWidth() < buttons.get(1).getX());
        assertEquals("Add a new zone", buttons.get(1).getMessage().getString());
    }

    private abstract static class Sheet extends LedgerSheet {
        Sheet() {
            font = mock(Font.class);
            when(font.width(anyString())).thenReturn(500);
            when(font.plainSubstrByWidth(anyString(), anyInt())).thenAnswer(returnsFirstArg());
            when(font.plainSubstrByWidth(anyString(), anyInt(), anyBoolean())).thenAnswer(returnsFirstArg());
            width = LedgerArt.WIDTH;
            height = LedgerArt.HEIGHT;
        }

        List<Button> header() {
            init();
            return children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(button -> button.getY() < LedgerArt.TOP).sorted(Comparator.comparingInt(Button::getX)).toList();
        }

        List<Button> depositToggle() {
            init();
            return children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(button -> button.getMessage().getString().startsWith(tr("deposit_locally"))).toList();
        }

        int fieldEnd() {
            NoShadowEditBox field = children().stream().filter(NoShadowEditBox.class::isInstance)
                    .map(NoShadowEditBox.class::cast).findFirst().orElseThrow();
            return field.getX() + field.getWidth();
        }
    }
}
