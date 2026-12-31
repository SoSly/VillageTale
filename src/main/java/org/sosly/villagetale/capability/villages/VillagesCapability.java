package org.sosly.villagetale.capability.villages;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.sosly.villagetale.api.capability.IVillagesCapability;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.network.packets.clientbound.VillageBoundary;

public class VillagesCapability implements IVillagesCapability {

    private final Map<UUID, VillageInfo> villages;
    private final Map<String, UUID> villagesByName;
    private Level level;
    private final VillageSimulation simulation = new VillageSimulation();

    public VillagesCapability() {
        this.villages = new HashMap<>();
        this.villagesByName = new HashMap<>();
    }

    public void setLevel(Level level) {
        this.level = level;
    }

    public void tickSimulation() {
        if (level instanceof ServerLevel server) {
            simulation.tick(server, villages.values());
        }
    }

    @Override
    public VillageInfo getVillageAt(ChunkPos pos) {
        if (pos == null) {
            return null;
        }

        for (VillageInfo village : villages.values()) {
            if (village.containsChunk(pos)) {
                return village;
            }
        }

        return null;
    }

    @Override
    public UUID createVillage(BlockPos townHallPos, String villageName, int squadius) {
        if (townHallPos == null || villageName == null || villageName.trim().isEmpty()) {
            return null;
        }

        if (squadius < 1) {
            return null;
        }

        if (villagesByName.containsKey(villageName)) {
            return null;
        }

        UUID villageId = UUID.randomUUID();
        ChunkPos villageStartingChunk = new ChunkPos(townHallPos);
        VillageInfo newVillage = new VillageInfo(villageId, townHallPos, villageStartingChunk, villageName, squadius);

        for (VillageInfo existingVillage : villages.values()) {
            if (existingVillage.overlaps(newVillage, CommonConfig.minVillageDistance)) {
                return null;
            }
        }

        villages.put(villageId, newVillage);
        villagesByName.put(villageName, villageId);

        if (level.isClientSide) {
            return villageId;
        }

        VillageBoundary.send((ServerLevel) level, villageId, villageStartingChunk, squadius);
        return villageId;
    }

    @Override
    public boolean removeVillage(UUID villageId) {
        if (villageId == null) {
            return false;
        }

        VillageInfo village = villages.remove(villageId);
        if (village == null) {
            return false;
        }

        villagesByName.remove(village.getVillageName());
        return true;
    }

    @Override
    public boolean canClaimChunk(ChunkPos pos, UUID excludeVillageId) {
        if (pos == null) {
            return false;
        }

        for (VillageInfo village : villages.values()) {
            if (excludeVillageId != null && village.getVillageId().equals(excludeVillageId)) {
                continue;
            }

            if (village.containsChunk(pos)) {
                return false;
            }
        }

        return true;
    }

    @Override
    public Collection<VillageInfo> getVillages() {
        return new ArrayList<>(villages.values());
    }

    @Override
    public VillageInfo getVillageById(UUID villageId) {
        if (villageId == null) {
            return null;
        }
        return villages.get(villageId);
    }

    @Override
    public VillageInfo getVillageByName(String villageName) {
        if (villageName == null || villageName.trim().isEmpty()) {
            return null;
        }

        UUID villageId = villagesByName.get(villageName);
        if (villageId == null) {
            return null;
        }

        return villages.get(villageId);
    }

    @Override
    public boolean updateTownHallPos(UUID villageId, BlockPos newPos) {
        if (villageId == null) {
            return false;
        }

        VillageInfo village = villages.get(villageId);
        if (village == null) {
            return false;
        }

        village.setTownHallPos(newPos);
        return true;
    }

    @Override
    public boolean updateVillageName(UUID villageId, String newName) {
        if (villageId == null || newName == null || newName.trim().isEmpty()) {
            return false;
        }

        VillageInfo village = villages.get(villageId);
        if (village == null) {
            return false;
        }

        String oldName = village.getVillageName();
        if (oldName.equals(newName)) {
            return true;
        }

        synchronized (villagesByName) {
            if (villagesByName.containsKey(newName)) {
                return false;
            }

            villagesByName.remove(oldName);
            village.setVillageName(newName);
            villagesByName.put(newName, villageId);
        }

        return true;
    }

    public void loadVillage(VillageInfo village) {
        if (village == null) {
            return;
        }

        villages.put(village.getVillageId(), village);
        villagesByName.put(village.getVillageName(), village.getVillageId());
    }

    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();

        ListTag villageList = new ListTag();
        for (VillageInfo village : villages.values()) {
            villageList.add(village.serializeNBT());
        }
        tag.put("villages", villageList);

        return tag;
    }

    public void deserializeNBT(CompoundTag tag) {
        if (!tag.contains("villages", Tag.TAG_LIST)) {
            return;
        }

        ListTag villageList = tag.getList("villages", Tag.TAG_COMPOUND);
        for (int i = 0; i < villageList.size(); i++) {
            CompoundTag villageTag = villageList.getCompound(i);
            VillageInfo village = VillageInfo.deserializeNBT(villageTag);
            if (village == null) {
                continue;
            }

            loadVillage(village);
        }
    }
}
