package org.sosly.villagetale.data;

import com.mojang.logging.LogUtils;
import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import org.slf4j.Logger;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.data.loaders.EntityDataLoader;
import org.sosly.villagetale.data.loaders.ProfessionDataLoader;
import org.sosly.villagetale.data.loaders.RecipeBlocksDataLoader;
import org.sosly.villagetale.data.loaders.ZoneTypeDataLoader;

public class DatapackReloadHandler {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final ProfessionDataLoader PROFESSION_DATA_LOADER = new ProfessionDataLoader();
    private static final ZoneTypeDataLoader ZONE_TYPE_DATA_LOADER = new ZoneTypeDataLoader();
    private static final EntityDataLoader ENTITY_DATA_LOADER = new EntityDataLoader();
    private static final RecipeBlocksDataLoader RECIPE_BLOCKS_DATA_LOADER = new RecipeBlocksDataLoader();

    public static void register(BiConsumer<ResourceLocation, PreparableReloadListener> register) {
        LOGGER.info("Registering VillageTale datapack loaders");
        register.accept(ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "professions"), PROFESSION_DATA_LOADER);
        register.accept(ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "zone_types"), ZONE_TYPE_DATA_LOADER);
        register.accept(ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "entities"), ENTITY_DATA_LOADER);
        register.accept(ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "recipe_blocks"), RECIPE_BLOCKS_DATA_LOADER);
    }
}
