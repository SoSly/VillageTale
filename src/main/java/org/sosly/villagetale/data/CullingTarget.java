package org.sosly.villagetale.data;

import java.util.UUID;
import net.minecraft.world.entity.animal.Animal;

public record CullingTarget(UUID penId, Animal animal) {}
