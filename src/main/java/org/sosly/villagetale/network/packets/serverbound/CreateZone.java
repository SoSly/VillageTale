package org.sosly.villagetale.network.packets.serverbound;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IZoneShape;
import org.sosly.villagetale.api.IZoneType;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.helper.ZoneValidationHelper;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.NetworkHandler;
import org.sosly.villagetale.network.ServerPacketHandler;
import org.sosly.villagetale.network.packets.clientbound.SyncVillageCapability;
import org.sosly.villagetale.network.packets.clientbound.ZoneBoundary;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.ZoneRegistry;
import org.sosly.villagetale.zone.shape.Cylinder;
import org.sosly.villagetale.zone.shape.Route;
import org.sosly.villagetale.zone.type.Mineshaft;
import org.sosly.villagetale.zone.type.TownHall;

public class CreateZone extends BasePacket {
    private final UUID villageId;
    private final String zoneName;
    private final ResourceLocation zoneType;
    private final CompoundTag shapeData;

    private CreateZone(UUID villageId, String zoneName, ResourceLocation zoneType, CompoundTag shapeData) {
        this.villageId = villageId;
        this.zoneName = zoneName;
        this.zoneType = zoneType;
        this.shapeData = shapeData;
    }

    public static void send(UUID villageId, String zoneName, ResourceLocation zoneType, IZoneShape shape) {
        CompoundTag shapeData = shape.serializeNBT();
        shapeData.putString("shapeId", shape.getID().toString());
        CreateZone packet = new CreateZone(villageId, zoneName, zoneType, shapeData);
        NetworkHandler.CHANNEL.sendToServer(packet);
    }

    public static void encode(CreateZone msg, FriendlyByteBuf buffer) {
        buffer.writeUUID(msg.villageId);
        buffer.writeUtf(msg.zoneName);
        buffer.writeResourceLocation(msg.zoneType);
        buffer.writeNbt(msg.shapeData);
    }

    public static CreateZone decode(FriendlyByteBuf buffer) {
        CreateZone msg;

        try {
            UUID villageId = buffer.readUUID();
            String zoneName = buffer.readUtf();
            ResourceLocation zoneType = buffer.readResourceLocation();
            CompoundTag shapeData = buffer.readNbt();
            msg = new CreateZone(villageId, zoneName, zoneType, shapeData);
        } catch (IndexOutOfBoundsException | IllegalArgumentException err) {
            VillageTale.LOGGER.error("Exception while reading CreateZone: {}", err.toString());
            return null;
        }

        msg.messageIsValid = true;
        return msg;
    }

    public static void handle(CreateZone msg, Supplier<NetworkEvent.Context> ctx) {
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

            ServerLevel level = player.serverLevel();
            VillageInfo village = level.getCapability(Capabilities.VILLAGES_CAPABILITY)
                    .map(villages -> villages.getVillageById(msg.villageId)).orElse(null);
            if (village == null || msg.shapeData == null || msg.zoneName.isBlank() || msg.zoneName.length() > 64) {
                player.sendSystemMessage(Component.translatable("villagetale.ledger.invalid_zone"));
                return;
            }
            IZoneType type = ZoneRegistry.INSTANCE.type(msg.zoneType);
            if (type == null || type instanceof Mineshaft || type instanceof TownHall) {
                player.sendSystemMessage(Component.literal("Invalid zone type: " + msg.zoneType));
                return;
            }

            ResourceLocation shapeId = ResourceLocation.tryParse(msg.shapeData.getString("shapeId"));
            IZoneShape shape = ZoneRegistry.INSTANCE.shape(shapeId);
            if (shape == null) {
                player.sendSystemMessage(Component.literal("Invalid zone shape: " + shapeId));
                return;
            }
            shape.deserializeNBT(msg.shapeData);

            if (shape instanceof Route route && route.getPath().isEmpty()
                    || shape instanceof Cylinder cylinder && (cylinder.getRadius() < 1 || cylinder.getHeight() < 1)
                    || shape.getBounds().getXsize() < 1 || shape.getBounds().getYsize() < 1 || shape.getBounds().getZsize() < 1) {
                player.sendSystemMessage(Component.translatable("villagetale.ledger.invalid_zone"));
                return;
            }
            if (!ZoneValidationHelper.isBoxWithinBoundary(village, shape.getBounds())
                    || shape.getBounds().minY < level.getMinBuildHeight() || shape.getBounds().maxY > level.getMaxBuildHeight()) {
                player.sendSystemMessage(Component.translatable("villagetale.command.zone.outside_boundary"));
                return;
            }
            Zone zone = new Zone(level, UUID.randomUUID(), villageCapability, villageCapability.getZones().size(), shape, type);
            zone.setName(msg.zoneName);

            villageCapability.addZone(zone);

            ZoneBoundary.sendToPlayer(player, zone.getUUID(), msg.villageId, shape);
            SyncVillageCapability.open(player, villageCapability);
        });
    }

    public UUID getVillageId() {
        return villageId;
    }

    public String getZoneName() {
        return zoneName;
    }

    public ResourceLocation getZoneType() {
        return zoneType;
    }

    public CompoundTag getShapeData() {
        return shapeData;
    }
}
