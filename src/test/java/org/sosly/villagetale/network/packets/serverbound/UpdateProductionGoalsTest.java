package org.sosly.villagetale.network.packets.serverbound;

import io.netty.buffer.Unpooled;
import java.util.Map;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.sosly.villagetale.api.capability.IVillageCapability.Permission;
import org.sosly.villagetale.capability.village.VillageCapability;
import org.sosly.villagetale.network.packets.serverbound.UpdateProductionGoals.Action;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdateProductionGoalsTest {
    private final UUID owner = UUID.randomUUID();
    private final UUID id = UUID.randomUUID();
    private final ResourceLocation bread = ResourceLocation.parse("minecraft:bread");
    private final ResourceLocation wheat = ResourceLocation.parse("minecraft:wheat");
    private final VillageCapability village = new VillageCapability();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void onlyOwnersMayCreateEditOrRemoveGoalsForThisVillage() {
        village.setUUID(id);
        village.setPlayerPermission(owner, Permission.OWNER);
        var goals = Map.of(bread, 0, wheat, 128);
        var add = new UpdateProductionGoals(id, Action.ADD, goals);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            UpdateProductionGoals.encode(add, buffer);
            add = UpdateProductionGoals.decode(buffer);
        } finally {
            buffer.release();
        }
        assertFalse(add.apply(village, UUID.randomUUID()));
        assertFalse(new UpdateProductionGoals(UUID.randomUUID(), Action.ADD, goals).apply(village, owner));
        assertTrue(add.apply(village, owner));
        assertEquals(goals, village.getProduction().targets());
        assertFalse(new UpdateProductionGoals(id, Action.EDIT, goals).apply(village, owner));
        assertTrue(new UpdateProductionGoals(id, Action.EDIT, Map.of(wheat, 0)).apply(village, owner));
        var remove = new UpdateProductionGoals(id, Action.REMOVE, Map.of(bread, 0));
        assertFalse(remove.apply(village, UUID.randomUUID()));
        assertTrue(remove.apply(village, owner));
        assertEquals(Map.of(wheat, 0), village.getProduction().targets());
    }

    @Test
    void rejectsDuplicateIdsInOnePacket() {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeUUID(id);
            buffer.writeEnum(Action.ADD);
            buffer.writeVarInt(2);
            for (int i = 0; i < 2; i++) {
                buffer.writeResourceLocation(bread);
                buffer.writeVarInt(i);
            }
            assertFalse(UpdateProductionGoals.decode(buffer).isMessageValid());
        } finally {
            buffer.release();
        }
    }
}
