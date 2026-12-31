package org.sosly.villagetale.network.packets.clientbound;

import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.PacketTransport;


public class VillagerEquipmentSync extends BasePacket {
    public static final Type<VillagerEquipmentSync> TYPE = packetType("villager_equipment_sync");

    @Override
    public Type<VillagerEquipmentSync> type() {
        return TYPE;
    }

    private final int entityId;
    private final InteractionHand hand;
    private final ItemStack itemStack;

    private VillagerEquipmentSync(int entityId, InteractionHand hand, ItemStack itemStack) {
        this.entityId = entityId;
        this.hand = hand;
        this.itemStack = itemStack.copy();
    }

    public static void sendToNearbyPlayers(Villager villager, InteractionHand hand, ItemStack itemStack) {
        VillagerEquipmentSync packet = new VillagerEquipmentSync(villager.getId(), hand, itemStack);
        PacketTransport.tracking(villager, packet);
    }

    public static void encode(VillagerEquipmentSync msg, RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(msg.entityId);
        buffer.writeEnum(msg.hand);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, msg.itemStack);
    }

    public static VillagerEquipmentSync decode(RegistryFriendlyByteBuf buffer) {
        VillagerEquipmentSync msg;

        try {
            int entityId = buffer.readVarInt();
            InteractionHand hand = buffer.readEnum(InteractionHand.class);
            ItemStack itemStack = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
            msg = new VillagerEquipmentSync(entityId, hand, itemStack);
        } catch (IndexOutOfBoundsException | IllegalArgumentException err) {
            VillageTale.LOGGER.error("Exception while reading VillagerEquipmentSync: {}", err.toString());
            return null;
        }

        msg.messageIsValid = true;
        return msg;
    }

    public static void handle(VillagerEquipmentSync msg) {
        if (msg.isMessageValid()) {
            Client.handle(msg);
        }
    }

    private static class Client {
        private static void handle(VillagerEquipmentSync msg) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return;
            }

            Entity entity = mc.level.getEntity(msg.entityId);
            if (entity instanceof LivingEntity livingEntity) {
                livingEntity.setItemInHand(msg.hand, msg.itemStack);
            }
        }
    }

    public int getEntityId() {
        return entityId;
    }

    public InteractionHand getHand() {
        return hand;
    }

    public ItemStack getItemStack() {
        return itemStack;
    }
}
