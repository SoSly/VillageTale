package org.sosly.villagetale.entity.ai;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.data.Production;
import org.sosly.villagetale.data.Production.Demand;
import org.sosly.villagetale.entity.MemoryModuleTypes;
import org.sosly.villagetale.entity.Villager;

public record GatheringOrder(Production production, Set<ResourceLocation> products, Delivery delivery) {
    public record Delivery(IVillageZone butchery, Animal animal, long tick) {}

    public static ResourceLocation item(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }

    public static ResourceLocation crop(Block block) {
        if (block == Blocks.WHEAT) {
            return item(Items.WHEAT);
        }
        if (block == Blocks.BEETROOTS) {
            return item(Items.BEETROOT);
        }
        if (block == Blocks.TORCHFLOWER_CROP) {
            return item(Items.TORCHFLOWER);
        }
        return item(block.asItem());
    }

    public static <T> List<T> preferred(List<T> work, Function<T, ResourceLocation> product, Production production, long now) {
        if (production.targets().isEmpty()) {
            return work;
        }
        List<T> needed = new ArrayList<>();
        List<T> fallback = new ArrayList<>();
        for (T candidate : work) {
            Demand demand = production.demand(product.apply(candidate), now);
            if (demand == Demand.NEEDED) {
                needed.add(candidate);
            } else if (demand == Demand.UNLIMITED) {
                fallback.add(candidate);
            }
        }
        return needed.isEmpty() ? fallback : needed;
    }

    public static boolean claim(ServerLevel level, Villager villager, ResourceLocation product) {
        return claim(level, villager, Map.of(product, 1));
    }

    public static boolean claimSlaughter(ServerLevel level, Villager villager, IVillageZone butchery, Animal animal, int duration) {
        var village = StorageRoute.village(level, villager);
        if (village == null || !butchery.claim(animal.getUUID(), villager.getUUID(), duration, level.getGameTime())) {
            return false;
        }
        Production production = village.getProduction();
        var needed = new ButcherProducts(level, production).needed(animal);
        if (!claim(production, villager, needed, level.getGameTime())) {
            butchery.release(animal.getUUID());
            return false;
        }
        return true;
    }

    public static boolean claim(ServerLevel level, Villager villager, Map<ResourceLocation, Integer> yields) {
        var village = StorageRoute.village(level, villager);
        return village != null && claim(village.getProduction(), villager, yields, level.getGameTime());
    }

    private static boolean claim(Production production, Villager villager, Map<ResourceLocation, Integer> yields, long now) {
        if (villager.getBrain().hasMemoryValue(MemoryModuleTypes.GATHERING_ORDER.get())) {
            return false;
        }
        if (production.targets().isEmpty()) {
            return true;
        }
        Set<ResourceLocation> needed = new HashSet<>();
        for (var entry : yields.entrySet()) {
            ResourceLocation product = entry.getKey();
            if (!production.targets().containsKey(product)) {
                continue;
            }
            if (!production.claim(product, villager.getUUID(), entry.getValue(), now)) {
                needed.forEach(id -> production.release(id, villager.getUUID()));
                return false;
            }
            needed.add(product);
        }
        if (!needed.isEmpty()) {
            villager.getBrain().setMemory(MemoryModuleTypes.GATHERING_ORDER.get(), new GatheringOrder(production, needed, null));
        }
        return true;
    }

    public static void deliver(Villager villager, IVillageZone butchery, Animal animal, long now) {
        var brain = villager.getBrain();
        GatheringOrder order = brain.getMemory(MemoryModuleTypes.GATHERING_ORDER.get()).orElseThrow();
        Delivery handoff = new Delivery(butchery, animal, now);
        brain.setMemory(MemoryModuleTypes.GATHERING_ORDER.get(), new GatheringOrder(order.production, order.products, handoff));
        brain.setMemoryWithExpiry(MemoryModuleTypes.SLAUGHTERABLE_ENTITY.get(), animal, 200L);
    }

    public static boolean acceptDelivery(Villager villager, IVillageZone butchery, Animal animal) {
        var brain = villager.getBrain();
        GatheringOrder order = brain.getMemory(MemoryModuleTypes.GATHERING_ORDER.get()).orElse(null);
        if (order == null || order.delivery == null || order.delivery.butchery != butchery || order.delivery.animal != animal) {
            return false;
        }
        brain.setMemory(MemoryModuleTypes.GATHERING_ORDER.get(), new GatheringOrder(order.production, order.products, null));
        return true;
    }

    public static void checkDelivery(Villager villager, long now) {
        var brain = villager.getBrain();
        GatheringOrder order = brain.getMemory(MemoryModuleTypes.GATHERING_ORDER.get()).orElse(null);
        if (order == null || order.delivery == null || now == order.delivery.tick) {
            return;
        }
        Delivery delivery = order.delivery;
        if (brain.isActive(Activity.WORK) && brain.hasMemoryValue(MemoryModuleTypes.BUSY.get())
                && brain.isMemoryValue(MemoryModuleTypes.SLAUGHTERABLE_ENTITY.get(), delivery.animal)
                && delivery.animal.isAlive() && delivery.butchery.containsPosition(delivery.animal.blockPosition())) {
            return;
        }
        cancel(villager);
    }

    public static void cancel(Villager villager) {
        var brain = villager.getBrain();
        GatheringOrder order = brain.getMemory(MemoryModuleTypes.GATHERING_ORDER.get()).orElse(null);
        if (order == null) {
            return;
        }
        if (order.delivery != null) {
            brain.eraseMemory(MemoryModuleTypes.SLAUGHTERABLE_ENTITY.get());
            order.delivery.butchery.release(order.delivery.animal.getUUID());
        }
        order.products.forEach(id -> order.production.release(id, villager.getUUID()));
        brain.eraseMemory(MemoryModuleTypes.GATHERING_ORDER.get());
    }
}
