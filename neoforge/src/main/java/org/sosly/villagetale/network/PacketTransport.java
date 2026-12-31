package org.sosly.villagetale.network;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class PacketTransport {
    private PacketTransport() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("12");
        NetworkHandler.CLIENTBOUND.forEach(packet -> registerClientbound(registrar, packet));
        NetworkHandler.SERVERBOUND.forEach(packet -> registerServerbound(registrar, packet));
    }

    private static <T extends BasePacket> void registerClientbound(PayloadRegistrar registrar, NetworkHandler.Clientbound<T> packet) {
        registrar.playToClient(packet.type(), packet.codec(), (message, context) -> packet.handler().accept(message));
    }

    private static <T extends BasePacket> void registerServerbound(PayloadRegistrar registrar, NetworkHandler.Serverbound<T> packet) {
        registrar.playToServer(packet.type(), packet.codec(), (message, context) -> packet.handler().accept(message, (ServerPlayer) context.player()));
    }

    public static void sendToServer(BasePacket packet) {
        PacketDistributor.sendToServer(packet);
    }

    public static void send(ServerPlayer player, BasePacket packet) {
        PacketDistributor.sendToPlayer(player, packet);
    }

    public static void tracking(Entity entity, BasePacket packet) {
        PacketDistributor.sendToPlayersTrackingEntity(entity, packet);
    }

    public static void broadcast(ServerLevel level, BasePacket packet) {
        PacketDistributor.sendToPlayersInDimension(level, packet);
    }
}
