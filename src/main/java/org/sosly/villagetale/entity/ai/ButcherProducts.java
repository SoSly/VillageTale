package org.sosly.villagetale.entity.ai;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootTable;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.data.Production.Demand;
import org.sosly.villagetale.data.Production;

public final class ButcherProducts {
    private static final TagKey<Item> PRODUCTS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(VillageTale.MOD_ID, "butcher_products"));
    private final Map<ResourceLocation, Map<ResourceLocation, Integer>> byTable = new HashMap<>();
    private final ServerLevel level;
    private final Production production;

    public ButcherProducts(ServerLevel level, Production production) {
        this.level = level;
        this.production = production;
    }

    public Map<ResourceLocation, Integer> needed(Animal animal) {
        if (production.targets().isEmpty()) {
            return Map.of();
        }
        return byTable.computeIfAbsent(animal.getLootTable().location(), this::inspect);
    }

    private Map<ResourceLocation, Integer> inspect(ResourceLocation table) {
        Map<ResourceLocation, Integer> results = new HashMap<>();
        collect(table, new HashSet<>(), results);
        return results;
    }

    private void collect(ResourceLocation id, Set<ResourceLocation> visited, Map<ResourceLocation, Integer> results) {
        if (!visited.add(id)) {
            return;
        }
        LootTable table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
        JsonObject data = LootTable.DIRECT_CODEC.encodeStart(level.registryAccess().createSerializationContext(JsonOps.INSTANCE), table).getOrThrow().getAsJsonObject();
        if (!data.has("pools")) {
            return;
        }
        for (JsonElement pool : data.getAsJsonArray("pools")) {
            for (JsonElement entry : pool.getAsJsonObject().getAsJsonArray("entries")) {
                collectEntry(entry.getAsJsonObject(), visited, results);
            }
        }
    }

    private void collectEntry(JsonObject entry, Set<ResourceLocation> visited, Map<ResourceLocation, Integer> results) {
        if (GsonHelper.isArrayNode(entry, "children")) {
            for (JsonElement child : entry.getAsJsonArray("children")) {
                collectEntry(child.getAsJsonObject(), visited, results);
            }
        }
        String field = entry.has("value") ? "value" : "name";
        if (!GsonHelper.isStringValue(entry, field)) {
            return;
        }
        ResourceLocation name = ResourceLocation.tryParse(GsonHelper.getAsString(entry, field));
        if (name == null) {
            return;
        }
        switch (GsonHelper.getAsString(entry, "type", "")) {
            case "minecraft:item" -> add(name, results);
            case "minecraft:loot_table" -> collect(name, visited, results);
            case "minecraft:tag" -> BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, name))
                    .forEach(holder -> add(GatheringOrder.item(holder.value()), results));
            default -> { }
        }
    }

    private void add(ResourceLocation id, Map<ResourceLocation, Integer> results) {
        if (production.demand(id, level.getGameTime()) != Demand.NEEDED) {
            return;
        }
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
        if (stack.has(DataComponents.FOOD) || stack.is(PRODUCTS)) {
            results.put(id, 1);
        }
    }
}
