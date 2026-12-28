package org.sosly.villagetale.network.packets.serverbound;

import java.util.UUID;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.NetworkHandler;
import org.sosly.villagetale.network.ServerPacketHandler;
import org.sosly.villagetale.network.packets.clientbound.SyncVillageCapability;
import org.sosly.villagetale.profession.ProfessionRegistry;
import org.sosly.villagetale.zone.type.Home;
import org.sosly.villagetale.zone.type.Mineshaft;

public class UpdateVillagerAssignment extends BasePacket {
    public enum Field { PROFESSION, HOME, WORKPLACE }

    private final UUID villageId;
    private final UUID residentId;
    private final Field field;
    private final ResourceLocation profession;
    private final UUID zone;

    UpdateVillagerAssignment(UUID villageId, UUID residentId, Field field, @Nullable ResourceLocation profession, @Nullable UUID zone) {
        this.villageId = villageId;
        this.residentId = residentId;
        this.field = field;
        this.profession = profession;
        this.zone = zone;
        messageIsValid = field == Field.PROFESSION ? profession != null && zone == null : profession == null;
    }

    public static void profession(UUID village, UUID resident, ResourceLocation profession) {
        NetworkHandler.CHANNEL.sendToServer(new UpdateVillagerAssignment(village, resident, Field.PROFESSION, profession, null));
    }

    public static void assign(UUID village, UUID resident, Field field, @Nullable UUID zone) {
        NetworkHandler.CHANNEL.sendToServer(new UpdateVillagerAssignment(village, resident, field, null, zone));
    }

    public static void encode(UpdateVillagerAssignment msg, FriendlyByteBuf buffer) {
        buffer.writeUUID(msg.villageId);
        buffer.writeUUID(msg.residentId);
        buffer.writeEnum(msg.field);
        if (msg.field == Field.PROFESSION) {
            buffer.writeResourceLocation(msg.profession);
        } else {
            buffer.writeNullable(msg.zone, FriendlyByteBuf::writeUUID);
        }
    }

    public static UpdateVillagerAssignment decode(FriendlyByteBuf buffer) {
        UUID village = buffer.readUUID();
        UUID resident = buffer.readUUID();
        Field field = buffer.readEnum(Field.class);
        if (field == Field.PROFESSION) {
            return new UpdateVillagerAssignment(village, resident, field, buffer.readResourceLocation(), null);
        }
        return new UpdateVillagerAssignment(village, resident, field, null, buffer.readNullable(FriendlyByteBuf::readUUID));
    }

    public static void handle(UpdateVillagerAssignment msg, Supplier<NetworkEvent.Context> ctx) {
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
            Entity entity = player.serverLevel().getEntity(msg.residentId);
            Resident update = msg.validate(village);
            if (update == null || entity != null && !msg.isMember(entity)) {
                player.sendSystemMessage(Component.translatable("villagetale.ledger.invalid_assignment"));
                SyncVillageCapability.send(player, village);
            } else {
                village.putResident(update);
                if (entity instanceof Villager villager) {
                    villager.applyAssignments(player.serverLevel(), update);
                }
            }
        });
    }

    private boolean isMember(Entity entity) {
        return entity instanceof Villager villager && villager.isAlive() && villager.getVillage().filter(villageId::equals).isPresent();
    }

    @Nullable
    Resident validate(IVillageCapability village) {
        Resident current = village.getResidents().get(residentId);
        if (!messageIsValid || !villageId.equals(village.getUUID()) || current == null) {
            return null;
        }
        if (field == Field.PROFESSION) {
            return ProfessionRegistry.INSTANCE.getProfession(profession).isPresent() ? current.withProfession(profession) : null;
        }
        if (zone == null) {
            return field == Field.HOME ? current.withHome(null) : current.withWorkplace(null);
        }
        IVillageZone target = village.getZones().stream().filter(z -> zone.equals(z.getUUID())).findFirst().orElse(null);
        if (target == null || target.getType() == null || target.getType() instanceof Mineshaft) {
            return null;
        }
        if (field == Field.HOME) {
            return Home.ID.equals(target.getType().getID()) ? current.withHome(zone) : null;
        }
        boolean valid = current.requiresWorkplace() && ProfessionRegistry.INSTANCE.getProfession(current.profession())
                .filter(job -> job.isValidWorkZone(target)).isPresent();
        return valid ? current.withWorkplace(zone) : null;
    }
}
