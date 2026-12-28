package org.sosly.villagetale.network.packets.serverbound;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import org.sosly.villagetale.menu.ConversationMenu;
import org.sosly.villagetale.menu.LessonMenu;
import org.sosly.villagetale.menu.ResidentMenu;
import org.sosly.villagetale.network.BasePacket;
import org.sosly.villagetale.network.NetworkHandler;
import org.sosly.villagetale.network.ServerPacketHandler;

public class UpdateVillagerRecipes extends BasePacket {
    private final int containerId;
    private final ResourceLocation recipeId;
    private final boolean learn;

    private UpdateVillagerRecipes(int containerId, ResourceLocation recipeId, boolean learn) {
        this.containerId = containerId;
        this.recipeId = recipeId;
        this.learn = learn;
    }

    public static void send(int containerId, ResourceLocation recipeId, boolean learn) {
        NetworkHandler.CHANNEL.sendToServer(new UpdateVillagerRecipes(containerId, recipeId, learn));
    }

    public static void encode(UpdateVillagerRecipes msg, FriendlyByteBuf buffer) {
        buffer.writeVarInt(msg.containerId);
        buffer.writeResourceLocation(msg.recipeId);
        buffer.writeBoolean(msg.learn);
    }

    public static UpdateVillagerRecipes decode(FriendlyByteBuf buffer) {
        UpdateVillagerRecipes msg = new UpdateVillagerRecipes(buffer.readVarInt(), buffer.readResourceLocation(), buffer.readBoolean());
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
            if (player == null || !(player.containerMenu instanceof ResidentMenu menu)
                    || menu.containerId != msg.containerId || !menu.stillValid(player)) {
                return;
            }
            if (msg.learn && menu instanceof LessonMenu lesson) {
                lesson.teach(player, msg.recipeId);
            } else if (!msg.learn && menu instanceof ConversationMenu talk) {
                talk.forget(player, msg.recipeId);
            }
        });
    }
}
