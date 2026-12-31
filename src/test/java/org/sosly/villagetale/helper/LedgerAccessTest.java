package org.sosly.villagetale.helper;

import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.item.LedgerItem;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LedgerAccessTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void requiresTheLinkedLedgerInsideTheVillageIncludingItsOuterChunks() {
        UUID villageId = UUID.randomUUID();
        VillageInfo info = new VillageInfo(villageId, BlockPos.ZERO, new ChunkPos(0, 0), "Oak", 2);
        Player player = mock(Player.class);
        ItemStack ledger = mock(ItemStack.class);
        CompoundTag tag = new CompoundTag();
        when(ledger.getItem()).thenReturn(mock(LedgerItem.class));
        when(ledger.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)).thenAnswer(call -> CustomData.of(tag));
        when(player.getMainHandItem()).thenReturn(ledger);
        when(player.getOffhandItem()).thenReturn(ItemStack.EMPTY);
        when(player.chunkPosition()).thenReturn(new ChunkPos(-2, 2));
        assertFalse(LedgerAccess.canUse(player, info));
        tag.putUUID("VillageUUID", UUID.randomUUID());
        assertFalse(LedgerAccess.canUse(player, info));
        tag.putUUID("VillageUUID", villageId);
        assertTrue(LedgerAccess.canUse(player, info));
        when(player.chunkPosition()).thenReturn(new ChunkPos(-3, 2));
        assertFalse(LedgerAccess.canUse(player, info));
        assertFalse(LedgerAccess.canUse(player, null));
    }
}
