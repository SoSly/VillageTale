package org.sosly.villagetale.network.packets.serverbound;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.data.Production;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.NetworkHandler;
import org.sosly.villagetale.network.ServerPacketHandler;
import org.sosly.villagetale.network.packets.clientbound.SyncVillageCapability;

public final class UpdateProductionGoals extends BasePacket {
    enum Action { ADD, EDIT, REMOVE }

    private final UUID villageId;
    private final Action action;
    private final Map<ResourceLocation, Integer> goals;

    UpdateProductionGoals(UUID villageId, Action action, Map<ResourceLocation, Integer> goals) {
        this.villageId = villageId;
        this.action = action;
        this.goals = Map.copyOf(goals);
        messageIsValid = !goals.isEmpty() && (action == Action.ADD || goals.size() == 1);
    }

    public static void add(UUID village, Map<ResourceLocation, Integer> goals) {
        NetworkHandler.CHANNEL.sendToServer(new UpdateProductionGoals(village, Action.ADD, goals));
    }

    public static void edit(UUID village, ResourceLocation item, int quantity) {
        NetworkHandler.CHANNEL.sendToServer(new UpdateProductionGoals(village, Action.EDIT, Map.of(item, quantity)));
    }

    public static void remove(UUID village, ResourceLocation item) {
        NetworkHandler.CHANNEL.sendToServer(new UpdateProductionGoals(village, Action.REMOVE, Map.of(item, 0)));
    }

    public static void encode(UpdateProductionGoals msg, FriendlyByteBuf buffer) {
        buffer.writeUUID(msg.villageId);
        buffer.writeEnum(msg.action);
        buffer.writeVarInt(msg.goals.size());
        msg.goals.forEach((item, amount) -> {
            buffer.writeResourceLocation(item);
            buffer.writeVarInt(amount);
        });
    }

    public static UpdateProductionGoals decode(FriendlyByteBuf buffer) {
        UUID village = buffer.readUUID();
        Action action = buffer.readEnum(Action.class);
        int size = buffer.readVarInt();
        Map<ResourceLocation, Integer> goals = new HashMap<>();
        if (size > BuiltInRegistries.ITEM.size()) {
            return new UpdateProductionGoals(village, action, Map.of());
        }
        for (int i = 0; i < size; i++) {
            if (goals.put(buffer.readResourceLocation(), buffer.readVarInt()) != null) {
                return new UpdateProductionGoals(village, action, Map.of());
            }
        }
        return new UpdateProductionGoals(village, action, goals);
    }

    public static void handle(UpdateProductionGoals msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        if (!ServerPacketHandler.validateBasics(msg, context)) {
            return;
        }
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            IVillageCapability village = LedgerAccess.resolve(player, msg.villageId);
            if (village == null) {
                return;
            }
            if (!msg.apply(village, player.getUUID())) {
                player.sendSystemMessage(Component.translatable("villagetale.ledger.invalid_goals"));
                SyncVillageCapability.send(player, village);
                return;
            }
            SyncVillageCapability.ledgerChanged(player.serverLevel(), village);
        });
    }

    boolean apply(IVillageCapability village, UUID player) {
        if (!isMessageValid() || !villageId.equals(village.getUUID()) || !village.hasPermission(player, IVillageCapability.Permission.OWNER)) {
            return false;
        }
        Production production = village.getProduction();
        var entry = goals.entrySet().iterator().next();
        return switch (action) {
            case ADD -> production.add(goals);
            case EDIT -> production.edit(entry.getKey(), entry.getValue());
            case REMOVE -> production.remove(entry.getKey());
        };
    }
}
