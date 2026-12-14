package org.sosly.villagetale.entity;

import net.minecraft.SharedConstants;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.sosly.villagetale.data.VillagerStatProgression.Gain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VillagerStatGainFeedbackTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void sendsEachStatColorAboveTheVillagerWithAQuietChime() {
        assertFeedback(Gain.PHYSIQUE, new Vector3f(1.0F, 0.12F, 0.12F));
        assertFeedback(Gain.INTELLECT, new Vector3f(0.15F, 0.45F, 1.0F));
        assertFeedback(Gain.ENDURANCE, new Vector3f(1.0F, 0.85F, 0.1F));
    }

    private static void assertFeedback(Gain gain, Vector3f color) {
        Villager villager = mock(Villager.class);
        when(villager.getX()).thenReturn(1.0);
        when(villager.getY()).thenReturn(2.0);
        when(villager.getZ()).thenReturn(3.0);
        ServerLevel level = mock(ServerLevel.class);

        VillagerStatGainFeedback.show(level, villager, gain);

        ArgumentCaptor<DustParticleOptions> particle = ArgumentCaptor.forClass(DustParticleOptions.class);
        verify(level).sendParticles(particle.capture(), eq(1.0), eq(2.65), eq(3.0),
                eq(8), eq(0.22), eq(0.11), eq(0.22), eq(0.02));
        assertEquals(color, particle.getValue().getColor());
        verify(villager).playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.3F, 1.2F);
    }
}
