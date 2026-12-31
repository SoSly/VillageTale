package org.sosly.villagetale;

import com.mojang.logging.LogUtils;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Predicate;
import org.slf4j.Logger;
import org.sosly.villagetale.block.BlockTypes;
import org.sosly.villagetale.compat.CompatRegistry;
import org.sosly.villagetale.config.CommonConfig;
import org.sosly.villagetale.entity.Activities;
import org.sosly.villagetale.entity.EntityTypes;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.ai.SensorTypes;
import org.sosly.villagetale.event.RegisterProfessionsEvent;
import org.sosly.villagetale.event.RegisterZoneTypesEvent;
import org.sosly.villagetale.item.ItemTypes;
import org.sosly.villagetale.menu.ResidentMenu;
import org.sosly.villagetale.profession.ProfessionRegistry;
import org.sosly.villagetale.zone.ZoneRegistry;

public final class VillageTale {
    public static final String MOD_ID = "villagetale";
    public static final Logger LOGGER = LogUtils.getLogger();

    private VillageTale() {}

    static List<ModRegister<?>> registries() {
        return List.of(BlockTypes.BLOCKS, BlockTypes.ITEMS, BlockTypes.BLOCK_ENTITIES, ItemTypes.ITEMS,
                ResidentMenu.TYPES, EntityTypes.ENTITY_TYPES, MemoryModuleTypes.MEMORY_MODULE_TYPES,
                SensorTypes.SENSOR_TYPES, Activities.ACTIVITIES);
    }

    static void setup(Path configDir, Predicate<String> isLoaded) {
        CommonConfig.init(configDir);
        ZoneRegistry.onRegisterZoneTypes(new RegisterZoneTypesEvent(ZoneRegistry.INSTANCE));
        ProfessionRegistry.onRegisterProfessions(new RegisterProfessionsEvent(ProfessionRegistry.INSTANCE));
        CompatRegistry.registerCompats(isLoaded);
        LOGGER.info("VillageTale loaded");
    }
}
