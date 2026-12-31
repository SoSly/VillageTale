package org.sosly.villagetale.entity.ai;

import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.sensing.SensorType;
import org.sosly.villagetale.ModRegister;
import org.sosly.villagetale.entity.ai.sensor.DoesWorkstationNeedFuel;
import org.sosly.villagetale.entity.ai.sensor.HasBed;
import org.sosly.villagetale.entity.ai.sensor.HasFood;
import org.sosly.villagetale.entity.ai.sensor.HasFuel;
import org.sosly.villagetale.entity.ai.sensor.HasItemsToDeposit;
import org.sosly.villagetale.entity.ai.sensor.HasResources;
import org.sosly.villagetale.entity.ai.sensor.HasTool;
import org.sosly.villagetale.entity.ai.sensor.HasWorkZone;
import org.sosly.villagetale.entity.ai.sensor.HasWorkstationOutput;
import org.sosly.villagetale.entity.ai.sensor.IsEntityInPen;
import org.sosly.villagetale.entity.ai.sensor.IsFarmland;
import org.sosly.villagetale.entity.ai.sensor.IsFishableWater;
import org.sosly.villagetale.entity.ai.sensor.IsForest;
import org.sosly.villagetale.entity.ai.sensor.IsHungry;
import org.sosly.villagetale.entity.ai.sensor.IsItemInStorage;
import org.sosly.villagetale.entity.ai.sensor.IsMine;
import org.sosly.villagetale.entity.ai.sensor.IsWanderingAnimal;
import org.sosly.villagetale.entity.ai.sensor.VillagerHurtBySensor;
import org.sosly.villagetale.entity.ai.sensor.WhatShouldBeCrafted;
import org.sosly.villagetale.entity.ai.sensor.WhatShouldIMine;
import org.sosly.villagetale.entity.ai.sensor.WhereShouldICraft;
import org.sosly.villagetale.entity.ai.sensor.WhichAnimalsNeedSlaughtering;
import org.sosly.villagetale.entity.ai.sensor.WhichAnimalsNeedTending;

public class SensorTypes {
    public static final ModRegister<SensorType<?>> SENSOR_TYPES =
        new ModRegister<>(BuiltInRegistries.SENSOR_TYPE);

    public static final Supplier<SensorType<VillagerHurtBySensor>> HURT_BY =
        SENSOR_TYPES.register("hurt_by", () -> new SensorType<>(VillagerHurtBySensor::new));

    public static final Supplier<SensorType<HasFood>> HAS_FOOD =
        SENSOR_TYPES.register("has_food", () -> new SensorType<>(HasFood::new));

    public static final Supplier<SensorType<HasBed>> HAS_BED_IN_HOME_ZONE =
            SENSOR_TYPES.register("has_bed_in_home_zone", () -> new SensorType<>(HasBed::new));
    public static final Supplier<SensorType<HasItemsToDeposit>> HAS_ITEMS_TO_DEPOSIT =
            SENSOR_TYPES.register("has_items_to_deposit", () -> new SensorType<>(HasItemsToDeposit::new));

    public static final Supplier<SensorType<HasResources>> HAS_RESOURCE =
        SENSOR_TYPES.register("has_resource", () -> new SensorType<>(HasResources::new));

    public static final Supplier<SensorType<HasTool>> HAS_TOOL =
            SENSOR_TYPES.register("has_tool", () -> new SensorType<>(HasTool::new));

    public static final Supplier<SensorType<HasWorkZone>> HAS_WORK_ZONE =
            SENSOR_TYPES.register("has_work_zone", () -> new SensorType<>(HasWorkZone::new));

    public static final Supplier<SensorType<IsFarmland>> IS_FARMLAND =
            SENSOR_TYPES.register("is_farmland", () -> new SensorType<>(IsFarmland::new));

    public static final Supplier<SensorType<IsMine>> IS_MINE =
            SENSOR_TYPES.register("is_mine", () -> new SensorType<>(IsMine::new));

    public static final Supplier<SensorType<WhatShouldIMine>> WHAT_SHOULD_I_MINE =
            SENSOR_TYPES.register("what_should_i_mine", () -> new SensorType<>(WhatShouldIMine::new));

    public static final Supplier<SensorType<IsForest>> IS_FOREST =
            SENSOR_TYPES.register("is_forest", () -> new SensorType<>(IsForest::new));

    public static final Supplier<SensorType<IsHungry>> IS_HUNGRY =
            SENSOR_TYPES.register("is_hungry", () -> new SensorType<>(IsHungry::new));

    public static final Supplier<SensorType<IsItemInStorage>> IS_ITEM_IN_STORAGE =
            SENSOR_TYPES.register("is_item_in_storage", () -> new SensorType<>(IsItemInStorage::new));

    public static final Supplier<SensorType<IsWanderingAnimal>> IS_WANDERING_ANIMAL =
            SENSOR_TYPES.register("is_wandering_animal", () -> new SensorType<>(IsWanderingAnimal::new));

    public static final Supplier<SensorType<WhatShouldBeCrafted>> WHAT_SHOULD_BE_CRAFTED =
            SENSOR_TYPES.register("what_should_be_crafted", () -> new SensorType<>(WhatShouldBeCrafted::new));

    public static final Supplier<SensorType<WhereShouldICraft>> WHERE_SHOULD_I_CRAFT =
            SENSOR_TYPES.register("where_should_i_craft", () -> new SensorType<>(WhereShouldICraft::new));

    public static final Supplier<SensorType<WhichAnimalsNeedTending>> WHICH_ANIMALS_NEED_TENDING =
            SENSOR_TYPES.register("which_animals_need_tending", () -> new SensorType<>(WhichAnimalsNeedTending::new));

    public static final Supplier<SensorType<HasWorkstationOutput>> HAS_WORKSTATION_OUTPUT =
            SENSOR_TYPES.register("has_workstation_output", () -> new SensorType<>(HasWorkstationOutput::new));

    public static final Supplier<SensorType<DoesWorkstationNeedFuel>> DOES_WORKSTATION_NEED_FUEL =
            SENSOR_TYPES.register("does_workstation_need_fuel", () -> new SensorType<>(DoesWorkstationNeedFuel::new));

    public static final Supplier<SensorType<HasFuel>> HAS_FUEL =
            SENSOR_TYPES.register("has_fuel", () -> new SensorType<>(HasFuel::new));

    public static final Supplier<SensorType<IsEntityInPen>> IS_ENTITY_IN_PEN =
            SENSOR_TYPES.register("is_entity_in_pen", () -> new SensorType<>(IsEntityInPen::new));

    public static final Supplier<SensorType<WhichAnimalsNeedSlaughtering>> WHICH_ANIMALS_NEED_SLAUGHTERING =
            SENSOR_TYPES.register("which_animals_need_slaughtering", () -> new SensorType<>(WhichAnimalsNeedSlaughtering::new));

    public static final Supplier<SensorType<IsFishableWater>> IS_FISHABLE_WATER =
            SENSOR_TYPES.register("is_fishable_water", () -> new SensorType<>(IsFishableWater::new));
}
