package org.sosly.villagetale.network.packets.serverbound;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraftforge.network.NetworkEvent;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.helper.ZoneValidationHelper;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.NetworkHandler;
import org.sosly.villagetale.network.ServerPacketHandler;
import org.sosly.villagetale.network.packets.clientbound.SyncVillageCapability;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.ZoneRegistry;
import org.sosly.villagetale.zone.shape.Cylinder;
import org.sosly.villagetale.zone.type.Mineshaft;
import org.sosly.villagetale.zone.type.TownHall;

public final class ReplanZone extends BasePacket {
    private final UUID villageId;
    private final UUID zoneId;
    private final CompoundTag selection;

    ReplanZone(UUID villageId, UUID zoneId, CompoundTag selection) {
        this.villageId = villageId;
        this.zoneId = zoneId;
        this.selection = selection;
        messageIsValid = selection != null;
    }

    public static void send(UUID villageId, UUID zoneId, IZoneShape shape) {
        NetworkHandler.CHANNEL.sendToServer(new ReplanZone(villageId, zoneId, shape.serializeNBT()));
    }

    public static void encode(ReplanZone msg, FriendlyByteBuf buffer) {
        buffer.writeUUID(msg.villageId);
        buffer.writeUUID(msg.zoneId);
        buffer.writeNbt(msg.selection);
    }

    public static ReplanZone decode(FriendlyByteBuf buffer) {
        return new ReplanZone(buffer.readUUID(), buffer.readUUID(), buffer.readNbt());
    }

    public static void handle(ReplanZone msg, Supplier<NetworkEvent.Context> ctx) {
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
            ServerLevel level = player.serverLevel();
            VillageInfo info = level.getCapability(Capabilities.VILLAGES_CAPABILITY)
                    .map(villages -> villages.getVillageById(msg.villageId)).orElse(null);
            Optional<Component> error = msg.apply(village, info, level);
            if (error.isPresent()) {
                player.sendSystemMessage(error.get());
                return;
            }
            SyncVillageCapability.open(player, village);
        });
    }

    Optional<Component> apply(IVillageCapability village, VillageInfo info, LevelHeightAccessor level) {
        IVillageZone target = village.getZones().stream().filter(zone -> zoneId.equals(zone.getUUID())).findFirst().orElse(null);
        if (!villageId.equals(village.getUUID()) || info == null || !villageId.equals(info.getVillageId())
                || !(target instanceof Zone zone) || zone.getType() == null || zone.getShape() == null
                || zone.getType() instanceof TownHall || zone.getType() instanceof Mineshaft) {
            return Optional.of(Component.translatable("villagetale.ledger.invalid_zone"));
        }
        IZoneShape shape = ZoneRegistry.INSTANCE.shape(zone.getShape().getID());
        if (shape == null || selection == null) {
            return Optional.of(Component.translatable("villagetale.ledger.invalid_zone"));
        }
        shape.deserializeNBT(selection);
        if (!shape.serializeNBT().equals(selection) || shape instanceof Cylinder cylinder
                && !cylinder.getBaseCenter().atY(0).equals(zone.getStartPosition().atY(0))) {
            return Optional.of(Component.translatable("villagetale.ledger.invalid_zone"));
        }
        Optional<Component> error = ZoneValidationHelper.validateSelection(info, level, shape);
        if (error.isEmpty()) {
            zone.setShape(shape);
            village.getResidents().values().stream()
                    .filter(person -> zoneId.equals(person.home()) && person.bed() != null && !shape.containsPosition(person.bed()))
                    .toList().forEach(person -> village.putResident(person.withBed(null)));
        }
        return error;
    }
}
