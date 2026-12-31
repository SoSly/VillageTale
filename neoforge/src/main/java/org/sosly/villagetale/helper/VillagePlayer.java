package org.sosly.villagetale.helper;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.util.FakePlayer;

public final class VillagePlayer extends FakePlayer {
    public VillagePlayer(ServerLevel level, GameProfile profile) {
        super(level, profile);
    }
}
