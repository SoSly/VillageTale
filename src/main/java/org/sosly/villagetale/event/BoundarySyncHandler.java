package org.sosly.villagetale.event;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.api.capability.IVillagesCapability;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.helper.VillagesHelper;
import org.sosly.villagetale.network.packets.clientbound.VillageBoundary;
import org.sosly.villagetale.network.packets.clientbound.ZoneBoundary;
import org.sosly.villagetale.zone.type.Mineshaft;

public class BoundarySyncHandler {

    public static void syncBoundariesToPlayer(ServerPlayer player) {
        ServerLevel level = player.serverLevel();

        IVillagesCapability villages = Capabilities.villages(level).orElse(null);
        if (villages == null) {
            return;
        }

        for (VillageInfo villageInfo : villages.getVillages()) {
            VillageBoundary.send(level, villageInfo.getVillageId(),
                    villageInfo.getVillageStartingChunk(), villageInfo.getSquadius());

            IVillageCapability village = VillagesHelper.getVillageCapability(level, villageInfo.getVillageId());
            if (village == null) {
                continue;
            }

            for (IVillageZone zone : village.getZones()) {
                if (zone.getType() instanceof Mineshaft) {
                    continue;
                }
                ZoneBoundary.sendToPlayer(player, zone.getUUID(), village.getUUID(), zone.getShape());
            }
        }
    }
}
