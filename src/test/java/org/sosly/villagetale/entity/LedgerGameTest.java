package org.sosly.villagetale.entity;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.api.capability.IVillagesCapability;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.profession.professions.Herder;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.shape.Point;
import org.sosly.villagetale.zone.type.Pen;

@GameTestHolder(VillageTale.MOD_ID)
@PrefixGameTestTemplate(false)
public class LedgerGameTest {
    @GameTest(template = "empty")
    public static void unloadedResidentReceivesLedgerEditsWhenItReturns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        IVillagesCapability villages = level.getCapability(Capabilities.VILLAGES_CAPABILITY).orElseThrow(AssertionError::new);
        IVillageCapability village = level.getChunkAt(pos).getCapability(Capabilities.VILLAGE_CAPABILITY).orElseThrow(AssertionError::new);
        UUID villageId = villages.createVillage(pos, "Ledger Test", 1);
        helper.assertTrue(villageId != null && village.getUUID() == null, "Test requires an unoccupied village chunk");
        village.setUUID(villageId);
        village.setName("Ledger Test");
        UUID pen = UUID.randomUUID();
        Villager original = EntityTypes.VILLAGER.get().create(level);
        try {
            village.addZone(new Zone(level, pen, village, 0, new Point(pos), new Pen()));
            original.setVillage(villageId);
            UUID id = original.getUUID();
            CompoundTag saved = new CompoundTag();
            original.addAdditionalSaveData(saved);
            original.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            Resident resident = village.getResidents().get(id);
            helper.assertTrue(resident != null, "Unloading must not end membership");
            village.putResident(resident.withProfession(Herder.ID).withWorkplace(pen));
            Villager restored = EntityTypes.VILLAGER.get().create(level);
            restored.setUUID(id);
            restored.setPos(pos.getX(), pos.getY(), pos.getZ());
            restored.readAdditionalSaveData(saved);
            restored.tick();
            helper.assertTrue(restored.getProfession().getID().equals(Herder.ID), "Saved entity must not overwrite the register");
            helper.assertTrue(restored.getBrain().getMemory(MemoryModuleTypes.WORK_ZONE.get()).filter(pen::equals).isPresent(), "Workplace was lost");
            restored.remove(Entity.RemovalReason.KILLED);
            helper.assertTrue(village.getResidents().isEmpty(), "Death must end membership");
        } finally {
            village.removeVillagerByUUID(original.getUUID());
            village.removeZone(pen);
            village.setUUID(null);
            villages.removeVillage(villageId);
        }
        helper.succeed();
    }
}
