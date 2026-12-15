package org.sosly.villagetale.client;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ClientDataManager {
    private static final Map<Integer, ResourceLocation> PROFESSION_CACHE = new HashMap<>();
    private static final Map<Integer, RecipeState> RECIPES_CACHE = new HashMap<>();

    public static ResourceLocation getCachedProfession(int entityId) {
        return PROFESSION_CACHE.get(entityId);
    }

    public static void cacheProfession(int entityId, ResourceLocation professionId) {
        PROFESSION_CACHE.put(entityId, professionId);
    }

    public static RecipeState getCachedRecipeState(int entityId) {
        return RECIPES_CACHE.get(entityId);
    }

    public static void cacheRecipes(int entityId, long capacity, Set<ResourceLocation> recipes) {
        RECIPES_CACHE.put(entityId, new RecipeState(capacity, Set.copyOf(recipes)));
    }

    public record RecipeState(long capacity, Set<ResourceLocation> recipes) { }

    public static void clearAll() {
        PROFESSION_CACHE.clear();
        RECIPES_CACHE.clear();
        BoundaryDataStorage.getInstance().clearAll();
        VillageDataManager.getInstance().clear();
        ZoneCreationManager.getInstance().cancel();
    }
}
