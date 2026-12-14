package org.sosly.villagetale.entity;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import org.joml.Vector3f;
import org.sosly.villagetale.data.VillagerStatProgression.Gain;

final class VillagerStatGainFeedback {
    private VillagerStatGainFeedback() {
    }

    static void show(ServerLevel level, Villager villager, Gain gain) {
        Vector3f color = switch (gain) {
            case PHYSIQUE -> new Vector3f(1.0F, 0.12F, 0.12F);
            case INTELLECT -> new Vector3f(0.15F, 0.45F, 1.0F);
            case ENDURANCE -> new Vector3f(1.0F, 0.85F, 0.1F);
        };
        DustParticleOptions particle = new DustParticleOptions(color, 0.8F);
        level.sendParticles(particle, villager.getX(), villager.getY() + 0.65, villager.getZ(),
                8, 0.22, 0.11, 0.22, 0.02);
        villager.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.3F, 1.2F);
    }
}
