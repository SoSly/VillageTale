package org.sosly.villagetale.capability.village;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.data.Production;
import org.sosly.villagetale.data.Requisitions;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.network.packets.clientbound.SyncVillageCapability;
import org.sosly.villagetale.network.packets.clientbound.ZoneBoundary;
import org.sosly.villagetale.zone.VillageStorage;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.type.MineEntrance;
import org.sosly.villagetale.zone.type.Mineshaft;

public class VillageCapability implements IVillageCapability {

    @Nullable
    private UUID id;

    private ResourceKey<Level> dimension;
    private Map<ResourceLocation, Integer> ordinals = Collections.synchronizedMap(new HashMap<>());
    private String name;
    private Map<UUID, IVillageZone> zones = Collections.synchronizedMap(new HashMap<>());
    private final Map<UUID, Resident> residents = new HashMap<>();
    private final VillageStorage storage = new VillageStorage(this);
    private final Production production = new Production(this::markDirty);
    private final Requisitions requisitions = new Requisitions(this::markDirty);
    private Map<UUID, Permission> players = Collections.synchronizedMap(new HashMap<>());
    private WeakReference<LevelChunk> chunk;
    private CompoundTag pending;

    @Override
    public UUID getUUID() {
        return id;
    }

    @Override
    public void setUUID(UUID uuid) {
        this.id = uuid;
    }

    @Override
    public LevelChunk getChunk() {
        return chunk == null ? null : chunk.get();
    }

    @Override
    public void setChunk(LevelChunk chunk) {
        this.chunk = new WeakReference<>(chunk);
        if (pending != null) {
            deserializeNBT(pending);
            pending = null;
        }
    }

    public void loadWhenAttached(CompoundTag tag) {
        pending = tag;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public void setName(String name) {
        this.name = name;
        markDirty();
    }

    @Override
    public List<IVillageZone> getZones() {
        return zones.values().stream().toList();
    }

    @Override
    public VillageStorage getStorage() {
        return storage;
    }

    @Override
    public Requisitions getRequisitions() {
        return requisitions;
    }

    @Override
    public Production getProduction() {
        return production;
    }

    @Override
    public void addZone(IVillageZone zone) {
        zones.put(zone.getUUID(), zone);
        markDirty();

        if (zone.getType() instanceof Mineshaft || chunk == null || chunk.get() == null) {
            return;
        }

        if (chunk.get().getLevel().isClientSide) {
            return;
        }

        ZoneBoundary.sendToDimension((ServerLevel) chunk.get().getLevel(), zone.getUUID(), this.id, zone.getShape());
    }

    @Override
    public boolean removeZone(UUID zoneId) {
        IVillageZone zone = zones.get(zoneId);
        if (zone == null || zone.getType() instanceof Mineshaft) {
            return false;
        }
        if (zone.getType() instanceof MineEntrance) {
            zones.values().removeIf(child -> child.getType() instanceof Mineshaft shaft && zoneId.equals(shaft.entrance()));
        }
        zones.remove(zoneId);
        for (Resident resident : residents.values()) {
            if (resident.assignedTo(zoneId)) {
                updateResident(zoneId.equals(resident.home()) ? resident.withHome(null) : resident.withWorkplace(null));
            }
        }
        markDirty();
        return true;
    }

    @Override
    public IVillageZone getZoneAt(BlockPos pos) {
        return zones.values().stream()
                .filter(zone -> zone.containsPosition(pos))
                .findFirst()
                .orElse(null);
    }

    @Override
    public Set<UUID> getVillagerUUIDs() {
        return getResidents().keySet();
    }

    @Override
    public Map<UUID, Resident> getResidents() {
        return Collections.unmodifiableMap(residents);
    }

    @Override
    public void putResident(Resident resident) {
        Resident previous = residents.get(resident.id());
        if (resident.equals(previous)) {
            return;
        }
        if (!Objects.equals(resident.bed(), previous == null ? null : previous.bed())) {
            transferBed(resident);
        }
        updateResident(resident);
        residentsChanged();
    }

    private void transferBed(Resident resident) {
        BlockPos bed = resident.bed();
        if (bed == null) {
            return;
        }
        residents.values().stream().filter(other -> bed.equals(other.bed())).findFirst()
                .ifPresent(other -> updateResident(other.withBed(null)));
    }

    private void updateResident(Resident resident) {
        Resident previous = residents.put(resident.id(), resident);
        if (previous != null && (!Objects.equals(previous.profession(), resident.profession())
                || !Objects.equals(previous.workplace(), resident.workplace()))) {
            cancelOrders(resident.id());
        }
        LevelChunk owner = getChunk();
        if (owner != null && owner.getLevel() instanceof ServerLevel level && level.getEntity(resident.id()) instanceof Villager villager
                && villager.getVillage().filter(id::equals).isPresent()) {
            villager.applyAssignments(level, resident);
        }
    }

    private void cancelOrders(UUID id) {
        production.releaseAll(id);
        LevelChunk owner = getChunk();
        for (var order : requisitions.forResident(id)) {
            UUID recipient = order.porter() == null ? id : order.porter();
            Villager reporter = owner != null && owner.getLevel() instanceof ServerLevel level
                    && level.getEntity(recipient) instanceof Villager villager ? villager : null;
            requisitions.fail(order, reporter, "reassigned");
        }
    }

    private void residentsChanged() {
        markDirty();
        LevelChunk owner = getChunk();
        if (owner != null && owner.getLevel() instanceof ServerLevel server) {
            SyncVillageCapability.ledgerChanged(server, this);
        }
    }

    @Override
    public boolean removeVillagerByUUID(UUID villager) {
        if (residents.remove(villager) == null) {
            return false;
        }
        cancelOrders(villager);
        residentsChanged();
        return true;
    }

    @Override
    public Map<UUID, Permission> getPlayerPermissions() {
        return players;
    }

    @Override
    public void setPlayerPermission(UUID player, Permission permission) {
        players.put(player, permission);
        markDirty();
    }

    @Override
    public boolean hasPermission(UUID player, Permission required) {
        return players.containsKey(player) && players.get(player).equals(required);
    }

    private void markDirty() {
        LevelChunk chunk = getChunk();
        if (chunk == null) {
            return;
        }

        chunk.setUnsaved(true);
    }

    public void destroy() {
        markDirty();
        this.id = null;
        this.dimension = null;
        this.ordinals = null;
        this.zones = null;
        this.residents.clear();
        this.players = null;
        this.chunk = null;
    }

    private RegistryAccess registries() {
        LevelChunk owner = getChunk();
        return owner == null || owner.getLevel() == null ? RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)
                : owner.getLevel().registryAccess();
    }

    public CompoundTag serializeNBT() {
        if (pending != null) {
            return pending;
        }
        CompoundTag tag = serializeZones(getZones());
        if (id != null) {
            tag.put("requisitions", requisitions.serializeNBT(registries()));
        }
        return tag;
    }

    public CompoundTag serializeForLedger() {
        return serializeZones(getZones().stream().filter(zone -> !(zone.getType() instanceof Mineshaft)).toList());
    }

    private CompoundTag serializeZones(List<IVillageZone> included) {
        CompoundTag tag = new CompoundTag();
        if (id == null) {
            return tag;
        }

        tag.putUUID("village", id);
        tag.putString("name", name);
        tag.put("production", production.serializeNBT());

        ListTag zoneList = new ListTag();
        for (IVillageZone zone : included) {
            zoneList.add(zone.serializeNBT());
        }
        tag.put("zones", zoneList);

        ListTag villagerList = new ListTag();
        residents.values().forEach(resident -> villagerList.add(resident.serializeNBT()));
        tag.put("villagers", villagerList);

        ListTag playerList = new ListTag();
        players.forEach((key, value) -> {
            CompoundTag playerTag = new CompoundTag();
            playerTag.putUUID("player", key);
            playerTag.putString("permission", value.toString());
            playerList.add(playerTag);
        });
        tag.put("players", playerList);

        return tag;
    }

    public void deserializeNBT(CompoundTag tag) {
        if (!tag.contains("village")) {
            return;
        }

        id = tag.getUUID("village");
        name = tag.getString("name");
        production.deserializeNBT(tag.getCompound("production"));
        requisitions.deserializeNBT(tag.getList("requisitions", 10), registries());

        if (tag.contains("zones")) {
            ListTag zoneList = tag.getList("zones", 10);
            for (int i = 0; i < zoneList.size(); i++) {
                IVillageZone zone = new Zone(null);
                zone.deserializeNBT(this, zoneList.getCompound(i));
                zones.put(zone.getUUID(), zone);
            }
        }

        if (tag.contains("villagers")) {
            ListTag villagerList = tag.getList("villagers", 10);
            for (int i = 0; i < villagerList.size(); i++) {
                Resident resident = Resident.deserializeNBT(villagerList.getCompound(i));
                residents.put(resident.id(), resident);
            }
        }

        if (tag.contains("players")) {
            ListTag playerList = tag.getList("players", 10);
            for (int i = 0; i < playerList.size(); i++) {
                UUID uuid = playerList.getCompound(i).getUUID("player");
                Permission permission = Permission.fromString(playerList.getCompound(i).getString("permission"));
                players.put(uuid, permission);
            }
        }
    }
}
