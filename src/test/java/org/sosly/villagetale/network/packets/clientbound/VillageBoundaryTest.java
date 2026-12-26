package org.sosly.villagetale.network.packets.clientbound;

import io.netty.buffer.Unpooled;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.sosly.villagetale.client.BoundaryDataStorage;
import org.sosly.villagetale.data.VillageBoundaryData;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VillageBoundaryTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void serverCanVerifyPacketWithoutMinecraftClientClasses() throws Exception {
        URL classes = VillageBoundary.class.getProtectionDomain().getCodeSource().getLocation();
        try (URLClassLoader server = new URLClassLoader(new URL[]{classes}, getClass().getClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.startsWith("net.minecraft.client.")) {
                    throw new ClassNotFoundException(name);
                }
                if (name.equals(VillageBoundary.class.getName())) {
                    return findClass(name);
                }
                return super.loadClass(name, resolve);
            }
        }) {
            Class<?> packet = Class.forName(VillageBoundary.class.getName(), true, server);
            assertSame(server, packet.getClassLoader());
        }
    }

    @Test
    void clientAppliesDecodedBoundaryOnTheGameThread() {
        UUID id = UUID.randomUUID();
        ChunkPos center = new ChunkPos(-3, 12);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        VillageBoundary packet;
        try {
            VillageBoundary.encode(new VillageBoundary(id, center, 4), buffer);
            packet = VillageBoundary.decode(buffer);
        } finally {
            buffer.release();
        }

        NetworkEvent.Context context = mock(NetworkEvent.Context.class);
        when(context.getDirection()).thenReturn(NetworkDirection.PLAY_TO_CLIENT);
        when(context.enqueueWork(any())).thenReturn(CompletableFuture.completedFuture(null));
        VillageBoundary.handle(packet, () -> context);
        verify(context).setPacketHandled(true);
        ArgumentCaptor<Runnable> work = ArgumentCaptor.forClass(Runnable.class);
        verify(context).enqueueWork(work.capture());

        BoundaryDataStorage storage = BoundaryDataStorage.getInstance();
        try (MockedStatic<Minecraft> client = mockStatic(Minecraft.class)) {
            Minecraft minecraft = mock(Minecraft.class);
            client.when(Minecraft::getInstance).thenReturn(minecraft);
            minecraft.level = mock(ClientLevel.class);
            when(minecraft.level.dimension()).thenReturn(Level.OVERWORLD);
            work.getValue().run();

            VillageBoundaryData data = storage.getDimensionData(Level.OVERWORLD).getVillages().get(id);
            assertEquals(center, data.getCenterChunk());
            assertEquals(4, data.getSquadius());
        } finally {
            storage.removeVillage(Level.OVERWORLD, id);
        }
    }
}
