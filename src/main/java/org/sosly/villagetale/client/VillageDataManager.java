package org.sosly.villagetale.client;

import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.data.LedgerDetails;
import org.sosly.villagetale.helper.LedgerAccess;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@OnlyIn(Dist.CLIENT)
public class VillageDataManager {
    private static final VillageDataManager INSTANCE = new VillageDataManager();
    private final Map<UUID, IVillageCapability> villages = new HashMap<>();

    private LedgerDetails details;

    private VillageDataManager() {
    }

    public static VillageDataManager getInstance() {
        return INSTANCE;
    }

    public void updateVillageData(UUID villageId, IVillageCapability data) {
        villages.put(villageId, data);
    }

    public IVillageCapability getVillageData(UUID villageId) {
        return villages.get(villageId);
    }

    public LedgerDetails details() {
        return details;
    }

    public void setDetails(LedgerDetails details) {
        this.details = details;
    }

    public boolean canUse(Player player, UUID id) {
        return inVillage(player, id) && LedgerAccess.canUse(player, details.info());
    }

    public boolean inVillage(Player player, UUID id) {
        return player != null && details != null && details.info().getVillageId().equals(id)
                && details.dimension().equals(player.level().dimension().location()) && details.info().containsChunk(player.chunkPosition());
    }

    public void clear() {
        details = null;
        villages.clear();
    }
}
