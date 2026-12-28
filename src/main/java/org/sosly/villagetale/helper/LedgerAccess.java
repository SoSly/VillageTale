package org.sosly.villagetale.helper;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.item.LedgerItem;

public final class LedgerAccess {
    private LedgerAccess() {}

    public static boolean canUse(Player player, VillageInfo info) {
        return info != null && info.containsChunk(player.chunkPosition())
                && (linked(player.getMainHandItem(), info.getVillageId()) || linked(player.getOffhandItem(), info.getVillageId()));
    }

    private static boolean linked(ItemStack stack, UUID id) {
        return stack.getItem() instanceof LedgerItem && id.equals(LedgerItem.getVillageUUID(stack));
    }

    @Nullable
    public static IVillageCapability resolve(ServerPlayer player, UUID id) {
        VillageInfo info = player.serverLevel().getCapability(Capabilities.VILLAGES_CAPABILITY)
                .map(villages -> villages.getVillageById(id)).orElse(null);
        if (!canUse(player, info)) {
            player.sendSystemMessage(Component.translatable("villagetale.ledger.outside"));
            return null;
        }
        IVillageCapability village = VillagesHelper.getVillageCapability(player.serverLevel(), id);
        if (village == null || !id.equals(village.getUUID()) || !village.hasPermission(player.getUUID(), IVillageCapability.Permission.OWNER)) {
            player.sendSystemMessage(Component.translatable("villagetale.ledger.denied"));
            return null;
        }
        return village;
    }
}
