package org.sosly.villagetale.block;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.api.capability.IVillagesCapability;
import org.sosly.villagetale.api.IVillageZone;
import net.minecraft.world.level.ChunkPos;
import org.sosly.villagetale.block.TownHallLedgerState.Action;
import org.sosly.villagetale.block.TownHallLedgerState.Input;
import org.sosly.villagetale.block.TownHallLedgerState.Transition;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.data.VillageInfo;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.helper.LedgerSession;
import org.sosly.villagetale.item.LedgerItem;
import org.sosly.villagetale.zone.shape.Point;
import org.sosly.villagetale.zone.type.TownHall;
import org.sosly.villagetale.entity.Villager;
import net.minecraft.world.phys.AABB;

public class TownHallBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty HAS_BOOK = BlockStateProperties.HAS_BOOK;

    private static final VoxelShape NORTH_SOUTH_WALLS = Shapes.or(
        Block.box(2, 2, 4, 3, 14, 12), Block.box(13, 2, 4, 14, 14, 12));
    private static final VoxelShape EAST_WEST_WALLS = Shapes.or(
        Block.box(4, 2, 2, 12, 14, 3), Block.box(4, 2, 13, 12, 14, 14));

    // The lectern's outer side profile includes its base and stepped top, but not the center post.
    private static final Map<Direction, VoxelShape> OUTLINES = Map.of(
        Direction.NORTH, Shapes.or(LecternBlock.SHAPE_NORTH.getFaceShape(Direction.EAST), NORTH_SOUTH_WALLS),
        Direction.SOUTH, Shapes.or(LecternBlock.SHAPE_SOUTH.getFaceShape(Direction.EAST), NORTH_SOUTH_WALLS),
        Direction.EAST, Shapes.or(LecternBlock.SHAPE_EAST.getFaceShape(Direction.NORTH), EAST_WEST_WALLS),
        Direction.WEST, Shapes.or(LecternBlock.SHAPE_WEST.getFaceShape(Direction.NORTH), EAST_WEST_WALLS)
    );

    public TownHallBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HAS_BOOK, false));
    }

    @Override
    public TownHallBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TownHallBlockEntity(pos, state);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINES.get(state.getValue(FACING));
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HAS_BOOK);
    }

    private List<Villager> findFollowerVillagers(ServerLevel level, Player player) {
        AABB searchArea = player.getBoundingBox().inflate(32.0D);
        return level.getEntitiesOfClass(Villager.class, searchArea,
                villager -> villager.getFollowingPlayer().filter(player.getUUID()::equals).isPresent());
    }

    private static Input ledgerInput(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof LedgerItem) {
            return Input.LEDGER;
        }
        if (!held.isEmpty() || hand != InteractionHand.MAIN_HAND) {
            return Input.OTHER;
        }
        return player.isShiftKeyDown() ? Input.SNEAK_EMPTY_HAND : Input.EMPTY_HAND;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        TownHallLedgerState current = state.getValue(HAS_BOOK) ? TownHallLedgerState.OCCUPIED : TownHallLedgerState.EMPTY;
        Transition transition = current.interact(ledgerInput(player, hand));
        if (transition.action() == Action.PASS) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer mayor)
                || !(level.getBlockEntity(pos) instanceof TownHallBlockEntity hall)) {
            return InteractionResult.FAIL;
        }
        VillageInfo village = server.getCapability(Capabilities.VILLAGES_CAPABILITY)
                .map(villages -> villages.getVillageAt(new ChunkPos(pos))).orElse(null);
        if (village == null || !pos.equals(village.getTownHallPos())) {
            player.sendSystemMessage(Component.translatable("villagetale.townhall.unlinked"));
            return InteractionResult.CONSUME;
        }
        UUID id = village.getVillageId();
        IVillageCapability capability = LedgerAccess.ownedVillage(mayor, id);
        if (capability == null) {
            player.sendSystemMessage(Component.translatable("villagetale.ledger.denied"));
            return InteractionResult.CONSUME;
        }
        BlockState next = state.setValue(HAS_BOOK, transition.next() == TownHallLedgerState.OCCUPIED);
        switch (transition.action()) {
            case PLACE -> {
                if (!hall.placeLedger(player.getItemInHand(hand), id)) {
                    player.sendSystemMessage(Component.translatable("villagetale.townhall.occupied"));
                    return InteractionResult.CONSUME;
                }
                level.setBlockAndUpdate(pos, next);
                level.playSound(null, pos, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 1F, 1F);
                assignFollowers(server, mayor, village);
            }
            case REJECT -> player.sendSystemMessage(Component.translatable("villagetale.townhall.occupied"));
            case RETRIEVE -> {
                player.setItemInHand(hand, hall.takeLedger());
                level.setBlockAndUpdate(pos, next);
                LedgerSession.ledgerRemoved(server, pos);
            }
            case OPEN -> {
                if (hall.hasLedgerFor(id) && village.containsChunk(player.chunkPosition())) {
                    LedgerSession.openAtHall(mayor, capability, pos);
                }
            }
            default -> {
                return InteractionResult.PASS;
            }
        }
        return InteractionResult.CONSUME;
    }

    private void assignFollowers(ServerLevel level, ServerPlayer player, VillageInfo village) {
        List<Villager> followers = findFollowerVillagers(level, player);
        for (Villager follower : followers) {
            follower.setVillage(village.getVillageId());
            follower.setFollowingPlayer(null);
        }
        if (!followers.isEmpty()) {
            player.sendSystemMessage(Component.translatable("villagetale.townhall.assigned", followers.size(), village.getVillageName()));
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (state.is(newState.getBlock()) || level.isClientSide) {
            super.onRemove(state, level, pos, newState, isMoving);
            return;
        }

        if (!(level instanceof ServerLevel serverLevel)) {
            super.onRemove(state, level, pos, newState, isMoving);
            return;
        }

        if (level.getBlockEntity(pos) instanceof TownHallBlockEntity hall) {
            popResource(level, pos, hall.takeLedger());
        }
        IVillagesCapability villagesCapability = serverLevel.getCapability(Capabilities.VILLAGES_CAPABILITY).orElse(null);
        if (villagesCapability == null) {
            super.onRemove(state, level, pos, newState, isMoving);
            return;
        }

        VillageInfo village = villagesCapability.getVillageAt(new ChunkPos(pos));
        if (village == null || village.getTownHallPos() == null || !village.getTownHallPos().equals(pos)) {
            super.onRemove(state, level, pos, newState, isMoving);
            return;
        }

        LedgerSession.townHallRemoved(serverLevel, village.getVillageId());
        village.setTownHallPos(null);
        removeTownHallZone(serverLevel, village);
        VillageTale.LOGGER.info("Removed town hall at {} from village {}", pos, village.getVillageName());

        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);

        if (level.isClientSide || !(placer instanceof Player player)) {
            return;
        }

        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        onPlaced(serverLevel, pos, player);
    }

    private void onPlaced(ServerLevel level, BlockPos pos, Player player) {
        ChunkPos chunkPos = new ChunkPos(pos);

        IVillagesCapability villagesCapability = level.getCapability(Capabilities.VILLAGES_CAPABILITY)
                .orElseThrow(NullPointerException::new);
        handleVillageSetup(level, pos, chunkPos, player, villagesCapability);
    }

    private void handleVillageSetup(ServerLevel level, BlockPos pos, ChunkPos chunkPos, Player player,
                                   IVillagesCapability villagesCapability) {
        VillageInfo existingVillage = villagesCapability.getVillageAt(chunkPos);

        if (existingVillage != null) {
            handleExistingVillage(level, pos, existingVillage, player);
            return;
        }

        createNewVillage(level, pos, chunkPos, player, villagesCapability);
    }

    private void handleExistingVillage(ServerLevel level, BlockPos pos, VillageInfo village, Player player) {
        BlockPos existingTownHall = village.getTownHallPos();

        if (existingTownHall != null) {
            VillageTale.LOGGER.error("Cannot place Town Hall at {} - village {} already has one at {}", pos, village.getVillageName(), existingTownHall);
            if (player != null) {
                player.sendSystemMessage(Component.translatable("villagetale.townhall.already_exists", village.getVillageName(), existingTownHall.toShortString()));
            }
            level.destroyBlock(pos, true);
            return;
        }

        IVillagesCapability villagesCapability = level.getCapability(Capabilities.VILLAGES_CAPABILITY)
                .orElseThrow(NullPointerException::new);
        villagesCapability.updateTownHallPos(village.getVillageId(), pos);
        createTownHallZone(level, village);

        VillageTale.LOGGER.info("Added town hall for village {} at {}", village.getVillageName(), pos);

        if (player != null) {
            player.sendSystemMessage(Component.literal("Added town hall for village " + village.getVillageName()));
        }
    }

    private void createNewVillage(ServerLevel level, BlockPos pos, ChunkPos chunkPos, Player player,
                                 IVillagesCapability villagesCapability) {
        String villageName = player != null
            ? Component.translatable("villagetale.village.default_name", player.getName().getString()).getString()
            : "Village_" + System.currentTimeMillis();

        UUID newVillageId = villagesCapability.createVillage(pos, villageName, 3);

        if (newVillageId == null) {
            VillageTale.LOGGER.error("Failed to create village at {} - likely too close to another village", pos);
            if (player != null) {
                player.sendSystemMessage(Component.translatable("villagetale.townhall.too_close"));
            }
            level.destroyBlock(pos, true);
            return;
        }

        IVillageCapability cap = level.getChunk(chunkPos.x, chunkPos.z).getCapability(Capabilities.VILLAGE_CAPABILITY)
                .orElseThrow(NullPointerException::new);
        cap.setUUID(newVillageId);
        cap.setName(villageName);

        if (player != null) {
            cap.setPlayerPermission(player.getUUID(), IVillageCapability.Permission.OWNER);
        }

        VillageInfo village = villagesCapability.getVillageById(newVillageId);
        if (village != null) {
            createTownHallZone(level, village);
        }

        VillageTale.LOGGER.info("Created village {} at {} with ID {} and town hall at {}",
            villageName, chunkPos, newVillageId, pos);
    }

    private void createTownHallZone(ServerLevel level, VillageInfo info) {
        LevelChunk chunk = level.getChunk(info.getVillageStartingChunk().x, info.getVillageStartingChunk().z);
        IVillageCapability village = chunk.getCapability(Capabilities.VILLAGE_CAPABILITY).orElse(null);
        if (village == null) {
            return;
        }

        List<IVillageZone> zones = village.getZones();
        IVillageZone oldTownHall = zones.stream()
                .filter(zone -> zone.getType().getID() == TownHall.ID)
                .findAny()
                .orElse(null);
        if (oldTownHall != null) {
            village.removeZone(oldTownHall.getUUID());
        }

        BlockPos townHallPos = info.getTownHallPos();
        if (townHallPos == null) {
            return;
        }

        IVillageZone townHallZone = Point.builder(level, village, zones.size())
            .setPos(townHallPos)
            .setType(TownHall.ID)
            .build();
        townHallZone.setName("Town Hall");

        village.addZone(townHallZone);
        VillageTale.LOGGER.info("Created TownHall zone at {} for village {}", townHallPos, village.getName());
    }

    private void removeTownHallZone(ServerLevel level, VillageInfo info) {
        LevelChunk chunk = level.getChunk(info.getVillageStartingChunk().x, info.getVillageStartingChunk().z);
        IVillageCapability village = chunk.getCapability(Capabilities.VILLAGE_CAPABILITY).orElse(null);
        if (village == null) {
            return;
        }

        List<IVillageZone> zones = village.getZones();
        IVillageZone oldTownHall = zones.stream()
                .filter(zone -> zone.getType().getID() == TownHall.ID)
                .findAny()
                .orElse(null);
        if (oldTownHall != null) {
            village.removeZone(oldTownHall.getUUID());
        }

        VillageTale.LOGGER.info("Removed TownHall zone from village {}", village.getName());
    }
}
