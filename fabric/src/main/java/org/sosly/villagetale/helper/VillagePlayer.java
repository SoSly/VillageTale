package org.sosly.villagetale.helper;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.level.ServerLevel;

public final class VillagePlayer extends FakePlayer {
    public VillagePlayer(ServerLevel level, GameProfile profile) {
        super(level, profile);
    }
}
