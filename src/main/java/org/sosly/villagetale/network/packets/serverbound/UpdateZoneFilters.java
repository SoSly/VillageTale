package org.sosly.villagetale.network.packets.serverbound;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.NetworkHandler;
import org.sosly.villagetale.network.ServerPacketHandler;
import org.sosly.villagetale.network.packets.clientbound.SyncVillageCapability;
import org.sosly.villagetale.zone.type.AbstractZoneType;

public class UpdateZoneFilters extends BasePacket {
    private final UUID villageId;
    private final UUID zoneId;
    private final FilterType filterType;
    private final List<ResourceLocation> filters;

    public enum FilterType {
        ITEM,
        ENTITY
    }

    private UpdateZoneFilters(UUID villageId, UUID zoneId, FilterType filterType, List<ResourceLocation> filters) {
        this.villageId = villageId;
        this.zoneId = zoneId;
        this.filterType = filterType;
        this.filters = filters;
    }

    public static void send(UUID villageId, UUID zoneId, FilterType filterType, List<ResourceLocation> filters) {
        UpdateZoneFilters packet = new UpdateZoneFilters(villageId, zoneId, filterType, filters);
        NetworkHandler.CHANNEL.sendToServer(packet);
    }

    public static void encode(UpdateZoneFilters msg, FriendlyByteBuf buffer) {
        buffer.writeUUID(msg.villageId);
        buffer.writeUUID(msg.zoneId);
        buffer.writeEnum(msg.filterType);
        buffer.writeInt(msg.filters.size());
        for (ResourceLocation filter : msg.filters) {
            buffer.writeResourceLocation(filter);
        }
    }

    public static UpdateZoneFilters decode(FriendlyByteBuf buffer) {
        UpdateZoneFilters msg;

        try {
            UUID villageId = buffer.readUUID();
            UUID zoneId = buffer.readUUID();
            FilterType filterType = buffer.readEnum(FilterType.class);
            int size = buffer.readInt();
            List<ResourceLocation> filters = new ArrayList<>();
            for (int i = 0; i < size; i++) {
                filters.add(buffer.readResourceLocation());
            }
            msg = new UpdateZoneFilters(villageId, zoneId, filterType, filters);
        } catch (IndexOutOfBoundsException | IllegalArgumentException err) {
            VillageTale.LOGGER.error("Exception while reading UpdateZoneFilters: {}", err.toString());
            return null;
        }

        msg.messageIsValid = true;
        return msg;
    }

    public static void handle(UpdateZoneFilters msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        if (!ServerPacketHandler.validateBasics(msg, context)) {
            return;
        }

        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }

            IVillageCapability villageCapability = LedgerAccess.resolve(player, msg.villageId);
            if (villageCapability == null) {
                return;
            }

            IVillageZone zone = villageCapability.getZones().stream()
                    .filter(z -> z.getUUID().equals(msg.zoneId))
                    .findFirst()
                    .orElse(null);

            if (zone == null) {
                player.sendSystemMessage(Component.literal("Zone not found"));
                return;
            }

            if (msg.filterType == FilterType.ITEM) {
                msg.setItemFilters(player, zone);
            } else {
                msg.setEntityFilters(player, zone);
            }

            SyncVillageCapability.send(player, villageCapability);
        });
    }

    private void setItemFilters(ServerPlayer player, IVillageZone zone) {
        if (!(zone.getType() instanceof AbstractZoneType type) || !type.supportsItemFilters()
                || !type.getItemFilter().getAllItemIds().containsAll(filters)) {
            player.sendSystemMessage(Component.translatable("villagetale.ledger.invalid_filter"));
            return;
        }

        List<ItemStack> itemFilters = new ArrayList<>();
        for (ResourceLocation itemId : filters) {
            itemFilters.add(new ItemStack(BuiltInRegistries.ITEM.get(itemId)));
        }

        zone.setFilter(itemFilters);
    }

    private void setEntityFilters(ServerPlayer player, IVillageZone zone) {
        if (!(zone.getType() instanceof AbstractZoneType type) || !type.supportsEntityFilters()
                || !type.getEntityFilter().containsAll(filters)) {
            player.sendSystemMessage(Component.translatable("villagetale.ledger.invalid_filter"));
            return;
        }

        Set<ResourceLocation> entityFilters = new HashSet<>(filters);
        zone.setEntityTypeFilter(entityFilters);
    }

    public UUID getVillageId() {
        return villageId;
    }

    public UUID getZoneId() {
        return zoneId;
    }

    public FilterType getFilterType() {
        return filterType;
    }

    public List<ResourceLocation> getFilters() {
        return filters;
    }
}
