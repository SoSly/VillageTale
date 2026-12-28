package org.sosly.villagetale.event;

import io.netty.buffer.Unpooled;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.SharedConstants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.network.packets.serverbound.EndVillagerConversation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class VillagerInteractionHandlerTest {
    private static final int VILLAGER_ID = 42;
    private final MinecraftServer server = mock(MinecraftServer.class);
    private final PlayerList players = mock(PlayerList.class);
    private final ServerLevel level = mock(ServerLevel.class);
    private final Mob villager = mock(Mob.class);
    private final PathNavigation navigation = mock(PathNavigation.class);
    private ServerPlayer player;

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void setUp() {
        when(server.getPlayerList()).thenReturn(players);
        when(level.dimension()).thenReturn(Level.OVERWORLD);
        when(level.getEntity(VILLAGER_ID)).thenReturn(villager);
        when(villager.getId()).thenReturn(VILLAGER_ID);
        when(villager.getNavigation()).thenReturn(navigation);
        when(villager.isAlive()).thenReturn(true);
        player = createPlayer();
    }

    @AfterEach
    void cleanUp() {
        VillagerInteractionHandler.endConversation(player, VILLAGER_ID);
    }

    @Test
    void pausesOnlyTheTargetAndReleasesItWhenThePlayerMovesAway() {
        VillagerInteractionHandler.beginConversation(player, villager);
        assertTrue(VillagerInteractionHandler.paused(villager));
        assertFalse(VillagerInteractionHandler.paused(mock(Mob.class)));
        when(player.distanceToSqr(villager)).thenReturn(65.0);
        tick();
        assertFalse(VillagerInteractionHandler.paused(villager));
    }

    @Test
    void closingLedgerStopsInterruptingNavigation() {
        VillagerInteractionHandler.beginConversation(player, villager);
        clearInvocations(navigation);
        tick();
        verify(navigation).stop();

        clearInvocations(navigation);
        closeThroughPacket(player, VILLAGER_ID);
        tick();
        verifyNoInteractions(navigation);
    }

    @Test
    void closingLedgerDoesNotEndAnotherPlayersConversation() {
        ServerPlayer otherPlayer = createPlayer();
        try {
            VillagerInteractionHandler.beginConversation(player, villager);
            VillagerInteractionHandler.beginConversation(otherPlayer, villager);
            closeThroughPacket(player, VILLAGER_ID);
            clearInvocations(navigation);

            tick();
            verify(navigation).stop();

            clearInvocations(navigation);
            closeThroughPacket(otherPlayer, VILLAGER_ID);
            tick();
            verifyNoInteractions(navigation);
        } finally {
            VillagerInteractionHandler.endConversation(otherPlayer, VILLAGER_ID);
        }
    }

    @Test
    void wrongTargetDoesNotEndTheConversationButLogoutDoes() {
        VillagerInteractionHandler.beginConversation(player, villager);
        closeThroughPacket(player, VILLAGER_ID + 1);
        clearInvocations(navigation);
        tick();
        verify(navigation).stop();

        clearInvocations(navigation);
        VillagerInteractionHandler.onPlayerLogout(new PlayerLoggedOutEvent(player));
        tick();
        verifyNoInteractions(navigation);
    }

    private ServerPlayer createPlayer() {
        ServerPlayer player = mock(ServerPlayer.class);
        UUID id = UUID.randomUUID();
        when(player.getUUID()).thenReturn(id);
        when(player.serverLevel()).thenReturn(level);
        when(player.isAlive()).thenReturn(true);
        when(players.getPlayer(id)).thenReturn(player);
        return player;
    }

    private void tick() {
        VillagerInteractionHandler.onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.END, () -> true, server));
    }

    private void closeThroughPacket(ServerPlayer player, int villagerEntityId) {
        NetworkEvent.Context context = mock(NetworkEvent.Context.class);
        when(context.getSender()).thenReturn(player);
        when(context.getDirection()).thenReturn(NetworkDirection.PLAY_TO_SERVER);
        when(context.enqueueWork(any(Runnable.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, Runnable.class).run();
            return CompletableFuture.completedFuture(null);
        });

        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeInt(villagerEntityId);
            EndVillagerConversation.handle(EndVillagerConversation.decode(buffer), () -> context);
        } finally {
            buffer.release();
        }
    }
}
