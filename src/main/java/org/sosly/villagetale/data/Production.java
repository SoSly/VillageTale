package org.sosly.villagetale.data;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import org.sosly.villagetale.zone.Claim;
import org.sosly.villagetale.zone.VillageStorage;

public final class Production {
    public static final int CLAIM_DURATION = 2400;
    private final Map<ResourceLocation, Integer> targets = new HashMap<>();
    private final Map<ResourceLocation, Map<UUID, Reservation>> claims = new HashMap<>();
    private final Runnable changed;
    private Map<ResourceLocation, Long> stock = new HashMap<>();

    public enum Demand { UNLIMITED, NEEDED, SATISFIED }

    private record Reservation(Claim claim, int amount) {}

    public Production(Runnable changed) {
        this.changed = changed;
    }

    public Map<ResourceLocation, Integer> targets() {
        return Collections.unmodifiableMap(targets);
    }

    public boolean add(Map<ResourceLocation, Integer> goals) {
        if (goals.isEmpty() || goals.entrySet().stream().anyMatch(entry -> targets.containsKey(entry.getKey())
                || !valid(entry.getKey(), entry.getValue()))) {
            return false;
        }
        targets.putAll(goals);
        changed.run();
        return true;
    }

    private static boolean valid(ResourceLocation item, int quantity) {
        return quantity >= 0 && BuiltInRegistries.ITEM.containsKey(item) && BuiltInRegistries.ITEM.get(item) != Items.AIR;
    }

    public boolean edit(ResourceLocation item, int quantity) {
        if (!targets.containsKey(item) || !valid(item, quantity)) {
            return false;
        }
        targets.put(item, quantity);
        changed.run();
        return true;
    }

    public boolean remove(ResourceLocation item) {
        if (targets.remove(item) == null) {
            return false;
        }
        stock.remove(item);
        changed.run();
        return true;
    }

    public void refresh(ServerLevel level, VillageStorage storage) {
        expire(level.getGameTime());
        if (!targets.isEmpty()) {
            stock = storage.count(level, targets.keySet());
        }
    }

    public Demand demand(ResourceLocation item, long now) {
        Integer target = targets.get(item);
        if (target == null) {
            return Demand.UNLIMITED;
        }
        long total = stock.getOrDefault(item, 0L);
        for (Reservation reservation : claims.getOrDefault(item, Map.of()).values()) {
            if (!reservation.claim().isExpired(now)) {
                total += reservation.amount();
            }
        }
        return total < target ? Demand.NEEDED : Demand.SATISFIED;
    }

    /** Authorize one action, reserving the full batch only for configured items. */
    public boolean claim(ResourceLocation item, UUID worker, int amount, long now) {
        if (amount <= 0) {
            return false;
        }
        Demand demand = demand(item, now);
        if (demand == Demand.UNLIMITED) {
            return true;
        }
        if (demand == Demand.SATISFIED || hasClaim(item, worker, now)) {
            return false;
        }
        claims.computeIfAbsent(item, key -> new HashMap<>()).put(worker, new Reservation(new Claim(worker, now + CLAIM_DURATION), amount));
        return true;
    }

    public boolean authorizes(ResourceLocation item, UUID worker, long now) {
        return !targets.containsKey(item) || hasClaim(item, worker, now);
    }

    public boolean hasClaim(ResourceLocation item, UUID worker, long now) {
        Reservation reservation = claims.getOrDefault(item, Map.of()).get(worker);
        return reservation != null && !reservation.claim().isExpired(now);
    }

    public void release(ResourceLocation item, UUID worker) {
        Map<UUID, Reservation> owners = claims.get(item);
        if (owners != null) {
            owners.remove(worker);
        }
    }

    public void releaseAll(UUID worker) {
        claims.values().forEach(owners -> owners.remove(worker));
    }

    private void expire(long now) {
        claims.values().forEach(owners -> owners.values().removeIf(reservation -> reservation.claim().isExpired(now)));
        claims.values().removeIf(Map::isEmpty);
    }

    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        targets.forEach((item, quantity) -> tag.putInt(item.toString(), quantity));
        return tag;
    }

    public void deserializeNBT(CompoundTag tag) {
        targets.clear();
        claims.clear();
        stock.clear();
        for (String key : tag.getAllKeys()) {
            ResourceLocation item = ResourceLocation.tryParse(key);
            if (item != null && tag.contains(key, Tag.TAG_INT) && valid(item, tag.getInt(key))) {
                targets.put(item, tag.getInt(key));
            }
        }
    }
}
