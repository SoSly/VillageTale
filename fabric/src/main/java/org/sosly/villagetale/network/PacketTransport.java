package org.sosly.villagetale.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public final class PacketTransport {
    private PacketTransport() {}

    public static void register() {
        NetworkHandler.CLIENTBOUND.forEach(PacketTransport::registerClientbound);
        NetworkHandler.SERVERBOUND.forEach(PacketTransport::registerServerbound);
    }

    private static <T extends BasePacket> void registerClientbound(NetworkHandler.Clientbound<T> packet) {
        PayloadTypeRegistry.playS2C().register(packet.type(), packet.codec());
    }

    private static <T extends BasePacket> void registerServerbound(NetworkHandler.Serverbound<T> packet) {
        PayloadTypeRegistry.playC2S().register(packet.type(), packet.codec());
        ServerPlayNetworking.registerGlobalReceiver(packet.type(), (message, context) -> packet.handler().accept(message, context.player()));
    }

    public static void registerClient() {
        NetworkHandler.CLIENTBOUND.forEach(PacketTransport::receive);
    }

    private static <T extends BasePacket> void receive(NetworkHandler.Clientbound<T> packet) {
        ClientPlayNetworking.registerGlobalReceiver(packet.type(), (message, context) -> packet.handler().accept(message));
    }

    public static void sendToServer(BasePacket packet) {
        ClientPlayNetworking.send(packet);
    }

    public static void send(ServerPlayer player, BasePacket packet) {
        ServerPlayNetworking.send(player, packet);
    }

    public static void tracking(Entity entity, BasePacket packet) {
        PlayerLookup.tracking(entity).forEach(player -> send(player, packet));
    }

    public static void broadcast(ServerLevel level, BasePacket packet) {
        level.players().forEach(player -> send(player, packet));
    }
}
