package org.sosly.villagetale.entity;

import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import org.sosly.villagetale.ModRegister;

public class EntityTypes {
    public static final ModRegister<EntityType<?>> ENTITY_TYPES =
        new ModRegister<>(BuiltInRegistries.ENTITY_TYPE);

    public static final Supplier<EntityType<Villager>> VILLAGER =
        ENTITY_TYPES.register("villager", () -> EntityType.Builder.of(Villager::new, MobCategory.CREATURE)
            .sized(0.6F, 1.95F)
            .clientTrackingRange(10)
            .build("villager"));

    public static final Supplier<EntityType<FishingBobber>> FISHING_BOBBER =
        ENTITY_TYPES.register("fishing_bobber", () -> EntityType.Builder.<FishingBobber>of(FishingBobber::new, MobCategory.MISC)
            .sized(0.25F, 0.25F)
            .noSave()
            .clientTrackingRange(4)
            .updateInterval(5)
            .build("fishing_bobber"));
}
