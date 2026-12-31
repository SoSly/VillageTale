package org.sosly.villagetale.network.packets.clientbound;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.client.ClientDataManager;
import org.sosly.villagetale.data.RecipeKnowledge;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.PacketTransport;

public class VillagerRecipesSync extends BasePacket {
    public static final Type<VillagerRecipesSync> TYPE = packetType("villager_recipes_sync");

    @Override
    public Type<VillagerRecipesSync> type() {
        return TYPE;
    }

    private final int entityId;
    private final long capacity;
    private final Set<ResourceLocation> recipes;

    private VillagerRecipesSync(int entityId, long capacity, Set<ResourceLocation> recipes) {
        this.entityId = entityId;
        this.capacity = capacity;
        this.recipes = recipes;
    }

    private static VillagerRecipesSync create(Villager villager) {
        RecipeKnowledge knowledge = villager.getRecipeKnowledge();
        return new VillagerRecipesSync(villager.getId(), knowledge.getRecipeCapacity(), knowledge.known());
    }

    public static void sendToPlayer(Villager villager, ServerPlayer player) {
        PacketTransport.send(player, create(villager));
    }

    public static void sendToNearbyPlayers(Villager villager) {
        PacketTransport.tracking(villager, create(villager));
    }

    public static void encode(VillagerRecipesSync msg, FriendlyByteBuf buffer) {
        buffer.writeVarInt(msg.entityId);
        buffer.writeVarLong(msg.capacity);
        buffer.writeInt(msg.recipes.size());
        for (ResourceLocation recipe : msg.recipes) {
            buffer.writeResourceLocation(recipe);
        }
    }

    public static VillagerRecipesSync decode(FriendlyByteBuf buffer) {
        VillagerRecipesSync msg;

        try {
            int entityId = buffer.readVarInt();
            long capacity = buffer.readVarLong();
            int recipeCount = buffer.readInt();
            Set<ResourceLocation> recipes = new HashSet<>();
            for (int i = 0; i < recipeCount; i++) {
                recipes.add(buffer.readResourceLocation());
            }
            msg = new VillagerRecipesSync(entityId, capacity, recipes);
        } catch (IndexOutOfBoundsException | IllegalArgumentException err) {
            VillageTale.LOGGER.error("Exception while reading VillagerRecipesSync: {}", err.toString());
            return null;
        }

        msg.messageIsValid = true;
        return msg;
    }

    public static void handle(VillagerRecipesSync msg) {
        if (msg.isMessageValid()) {
            Client.handle(msg);
        }
    }

    private static class Client {
        private static void handle(VillagerRecipesSync msg) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return;
            }

            Entity entity = mc.level.getEntity(msg.entityId);
            if (entity != null) {
                ClientDataManager.cacheRecipes(msg.entityId, msg.capacity, msg.recipes);
            }
        }
    }

    public int getEntityId() {
        return entityId;
    }

    public Set<ResourceLocation> getRecipes() {
        return recipes;
    }
}
