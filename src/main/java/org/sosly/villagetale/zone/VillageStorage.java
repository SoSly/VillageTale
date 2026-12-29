package org.sosly.villagetale.zone;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import org.sosly.villagetale.api.IVillageZone;
import org.sosly.villagetale.api.ZoneSetting;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.data.Resident;
import org.sosly.villagetale.data.TagKeys;
import org.sosly.villagetale.mixin.ContainerLootAccessor;
import org.sosly.villagetale.profession.ProfessionRegistry;
import org.sosly.villagetale.zone.type.Storage;

public final class VillageStorage {
    private static final int CLAIM_DURATION = 60;
    private final IVillageCapability village;
    private final Map<BlockPos, Claim> claims = new HashMap<>();

    public VillageStorage(IVillageCapability village) {
        this.village = village;
    }

    public enum Use { RETRIEVE, DEPOSIT, REQUISITION }

    public IVillageZone workplace(UUID worker) {
        Resident resident = village.getResidents().get(worker);
        if (resident == null || resident.workplace() == null) {
            return null;
        }
        return village.getZones().stream().filter(zone -> resident.workplace().equals(zone.getUUID())).findFirst().orElse(null);
    }

    private Stream<IVillageZone> communal(BlockPos origin) {
        return village.getZones().stream().filter(zone -> Storage.ID.equals(zone.getType().getID()))
                .sorted(Comparator.comparingDouble(zone -> origin.distSqr(zone.getStartPosition())));
    }

    public Stream<IVillageZone> zones(UUID worker, BlockPos origin, Use use) {
        if (use == Use.REQUISITION) {
            var order = village.getRequisitions().active(worker);
            if (order == null) {
                return Stream.empty();
            }
            if (order.atWorkplace()) {
                return village.getZones().stream().filter(zone -> order.workplace().equals(zone.getUUID()));
            }
            return communal(origin);
        }
        IVillageZone local = workplace(worker);
        if (local == null || use == Use.DEPOSIT && local.getConfiguration(ZoneSetting.DEPOSIT_LOCALLY.id()) != 1) {
            return communal(origin);
        }
        return Stream.concat(Stream.of(local), communal(origin));
    }

    public Map<ResourceLocation, Long> count(ServerLevel level, Set<ResourceLocation> items) {
        Set<BlockPos> positions = new HashSet<>();
        for (IVillageZone zone : village.getZones()) {
            if (Storage.ID.equals(zone.getType().getID())
                    || ProfessionRegistry.INSTANCE.getProfessions().stream().anyMatch(job -> job.isValidWorkZone(zone))) {
                positions.addAll(containers(level, zone));
            }
        }
        Map<ResourceLocation, Long> counts = new HashMap<>();
        for (BlockPos pos : positions) {
            countSlots(level, pos, items, counts);
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) == ChestType.LEFT) {
                countSlots(level, pos.relative(ChestBlock.getConnectedDirection(state)), items, counts);
            }
        }
        return counts;
    }

    private static void countSlots(ServerLevel level, BlockPos pos, Set<ResourceLocation> items, Map<ResourceLocation, Long> counts) {
        if (!(level.getBlockEntity(pos) instanceof Container container)) {
            return;
        }
        // Reading a slot in an unopened loot chest would generate its contents.
        if (container instanceof ContainerLootAccessor loot && loot.getVillageTaleLootTable() != null) {
            return;
        }
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (items.contains(id)) {
                counts.merge(id, (long) stack.getCount(), Long::sum);
            }
        }
    }

    public static Set<BlockPos> containers(ServerLevel level, IVillageZone zone) {
        Set<BlockPos> containers = new HashSet<>();
        AABB bounds = zone.getShape().getBounds();
        int lastX = SectionPos.blockToSectionCoord(Math.nextDown(bounds.maxX));
        int lastZ = SectionPos.blockToSectionCoord(Math.nextDown(bounds.maxZ));
        for (int x = SectionPos.blockToSectionCoord(bounds.minX); x <= lastX; x++) {
            for (int z = SectionPos.blockToSectionCoord(bounds.minZ); z <= lastZ; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) {
                    collect(level, zone, chunk, containers);
                }
            }
        }
        return containers;
    }

    private static void collect(ServerLevel level, IVillageZone zone, LevelChunk chunk, Set<BlockPos> containers) {
        for (BlockPos pos : chunk.getBlockEntitiesPos()) {
            if (!zone.containsPosition(pos)) {
                continue;
            }
            BlockPos container = primary(level, pos);
            if (container != null) {
                containers.add(container);
            }
        }
    }

    private static BlockPos primary(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(TagKeys.STORAGE_CONTAINERS)) {
            return null;
        }
        if (!(state.getBlock() instanceof ChestBlock) || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) {
            return pos;
        }
        BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
        if (!level.hasChunkAt(other)) {
            return null;
        }
        return state.getValue(ChestBlock.TYPE) == ChestType.RIGHT ? other : pos;
    }

    public boolean accessible(ServerLevel level, UUID worker, BlockPos pos, Use use) {
        if (!level.hasChunkAt(pos) || !pos.equals(primary(level, pos))) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        BlockPos other = state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) == ChestType.LEFT
                ? pos.relative(ChestBlock.getConnectedDirection(state)) : pos;
        return zones(worker, pos, use).anyMatch(zone -> zone.containsPosition(pos) || zone.containsPosition(other));
    }

    public boolean claim(BlockPos pos, UUID worker, long now) {
        claims.values().removeIf(claim -> claim.isExpired(now));
        return claims.putIfAbsent(pos, new Claim(worker, now + CLAIM_DURATION)) == null;
    }

    public void release(BlockPos pos, UUID worker) {
        claims.computeIfPresent(pos, (key, claim) -> claim.getVillagerUUID().equals(worker) ? null : claim);
    }
}
