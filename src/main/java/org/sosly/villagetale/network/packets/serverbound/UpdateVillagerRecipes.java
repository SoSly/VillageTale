package org.sosly.villagetale.network.packets.serverbound;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.IProfession;
import org.sosly.villagetale.data.RecipeKnowledge;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.NetworkHandler;
import org.sosly.villagetale.network.ServerPacketHandler;
import org.sosly.villagetale.network.packets.clientbound.VillagerRecipesSync;

public class UpdateVillagerRecipes extends BasePacket {
    private final int villagerEntityId;
    private final ResourceLocation recipeId;
    private final boolean learn;

    private UpdateVillagerRecipes(int villagerEntityId, ResourceLocation recipeId, boolean learn) {
        this.villagerEntityId = villagerEntityId;
        this.recipeId = recipeId;
        this.learn = learn;
    }

    public static void send(int villagerEntityId, ResourceLocation recipeId, boolean learn) {
        UpdateVillagerRecipes packet = new UpdateVillagerRecipes(villagerEntityId, recipeId, learn);
        NetworkHandler.CHANNEL.sendToServer(packet);
    }

    public static void encode(UpdateVillagerRecipes msg, FriendlyByteBuf buffer) {
        buffer.writeInt(msg.villagerEntityId);
        buffer.writeResourceLocation(msg.recipeId);
        buffer.writeBoolean(msg.learn);
    }

    public static UpdateVillagerRecipes decode(FriendlyByteBuf buffer) {
        UpdateVillagerRecipes msg;

        try {
            msg = new UpdateVillagerRecipes(buffer.readInt(), buffer.readResourceLocation(), buffer.readBoolean());
        } catch (IndexOutOfBoundsException | IllegalArgumentException err) {
            VillageTale.LOGGER.error("Exception while reading UpdateVillagerRecipes: {}", err.toString());
            return null;
        }

        msg.messageIsValid = true;
        return msg;
    }

    public static void handle(UpdateVillagerRecipes msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        if (!ServerPacketHandler.validateBasics(msg, context)) {
            return;
        }

        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }

            ServerLevel level = player.serverLevel();
            Entity entity = level.getEntity(msg.villagerEntityId);
            if (!(entity instanceof Villager villager)) {
                player.sendSystemMessage(Component.literal("Villager not found"));
                return;
            }

            if (villager.getVillage().map(id -> LedgerAccess.resolve(player, id)).isEmpty()) {
                return;
            }
            RecipeKnowledge knowledge = villager.getRecipeKnowledge();
            if (!msg.learn) {
                knowledge.forget(msg.recipeId);
            } else if (canTeach(level, villager, msg.recipeId)) {
                knowledge.learn(level, msg.recipeId);
            }

            VillagerRecipesSync.sendToPlayer(villager, player);
        });
    }

    private static boolean canTeach(ServerLevel level, Villager villager, ResourceLocation recipeId) {
        IProfession profession = villager.getProfession();
        if (profession == null) {
            return false;
        }

        return level.getRecipeManager().byKey(recipeId)
            .map(recipe -> profession.canLearnRecipe(recipe, level.registryAccess()))
            .orElse(false);
    }
}
