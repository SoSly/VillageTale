package org.sosly.villagetale.helper;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.block.TownHallBlockEntity;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.network.packets.clientbound.SetLedgerScreen;
import org.sosly.villagetale.network.packets.clientbound.SyncVillageCapability;

public final class LedgerSession {
    private static final Map<UUID, LedgerSession> OPEN = new HashMap<>();
    private final UUID villageId;
    private final BlockPos hall;
    private final int slot;
    private boolean surveying;
    private BlockPos bed;

    private LedgerSession(UUID villageId, BlockPos hall, int slot) {
        this.villageId = villageId;
        this.hall = hall;
        this.slot = slot;
    }

    public static void openAtHall(ServerPlayer player, IVillageCapability village, BlockPos pos) {
        new LedgerSession(village.getUUID(), pos.immutable(), -1).open(player, village, null);
    }

    public static void openHeld(ServerPlayer player, IVillageCapability village, ItemStack ledger) {
        openHeld(player, village, ledger, null);
    }

    public static void openHeld(ServerPlayer player, IVillageCapability village, ItemStack ledger, @Nullable BlockPos bed) {
        int slot = ledger == player.getOffhandItem() ? Inventory.SLOT_OFFHAND : player.getInventory().selected;
        new LedgerSession(village.getUUID(), null, slot).open(player, village, bed);
    }

    private void open(ServerPlayer player, IVillageCapability village, @Nullable BlockPos bed) {
        this.bed = bed;
        OPEN.put(player.getUUID(), this);
        SyncVillageCapability.open(player, village);
        SetLedgerScreen.send(player, villageId, true, bed);
    }

    public static boolean editingBed(ServerPlayer player, UUID village, BlockPos bed) {
        LedgerSession session = OPEN.get(player.getUUID());
        return session != null && village.equals(session.villageId) && bed.equals(session.bed)
                && LedgerAccess.linked(player.getInventory().getItem(session.slot), village);
    }

    static boolean canUse(ServerPlayer player, VillageInfo info) {
        LedgerSession session = OPEN.get(player.getUUID());
        if (session == null || !session.villageId.equals(info.getVillageId())) {
            return false;
        }
        if (session.hall == null) {
            return LedgerAccess.linked(player.getInventory().getItem(session.slot), session.villageId);
        }
        return session.hall.equals(info.getTownHallPos())
                && player.serverLevel().getBlockEntity(session.hall) instanceof TownHallBlockEntity entity
                && entity.hasLedgerFor(session.villageId);
    }

    public static void update(ServerPlayer player, Mode mode) {
        if (mode == Mode.CLOSED) {
            close(player.getUUID());
            return;
        }
        LedgerSession session = OPEN.get(player.getUUID());
        if (session == null) {
            return;
        }
        if (LedgerAccess.resolve(player, session.villageId) == null) {
            session.invalidate(player);
            return;
        }
        session.surveying = mode == Mode.SURVEYING;
    }

    public static boolean surveying(UUID player) {
        LedgerSession session = OPEN.get(player);
        return session != null && session.surveying;
    }

    public static void tick(ServerPlayer player) {
        LedgerSession session = OPEN.get(player.getUUID());
        if (session == null) {
            return;
        }
        VillageInfo info = player.serverLevel().getCapability(Capabilities.VILLAGES_CAPABILITY)
                .map(villages -> villages.getVillageById(session.villageId)).orElse(null);
        if (!player.isAlive() || info == null || !info.containsChunk(player.chunkPosition()) || !canUse(player, info)
                || LedgerAccess.ownedVillage(player, session.villageId) == null) {
            session.invalidate(player);
        }
    }

    public static void ledgerRemoved(ServerLevel level, BlockPos pos) {
        invalidateMatching(level, session -> pos.equals(session.hall));
    }

    public static void townHallRemoved(ServerLevel level, UUID villageId) {
        invalidateMatching(level, session -> villageId.equals(session.villageId) && (session.hall != null || session.surveying));
    }

    private static void invalidateMatching(ServerLevel level, Predicate<LedgerSession> matches) {
        for (ServerPlayer player : level.players()) {
            LedgerSession session = OPEN.get(player.getUUID());
            if (session != null && matches.test(session)) {
                session.invalidate(player);
            }
        }
    }

    private void invalidate(ServerPlayer player) {
        close(player.getUUID());
        SetLedgerScreen.send(player, villageId, false);
    }

    public static void close(UUID player) {
        OPEN.remove(player);
    }

    public enum Mode { BROWSING, SURVEYING, CLOSED }
}
