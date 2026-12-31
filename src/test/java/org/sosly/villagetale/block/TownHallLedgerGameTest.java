package org.sosly.villagetale.block;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.api.capability.IVillagesCapability;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.entity.EntityTypes;
import org.sosly.villagetale.entity.Villager;
import org.sosly.villagetale.helper.LedgerAccess;
import org.sosly.villagetale.helper.LedgerSession;
import org.sosly.villagetale.helper.VillagePlayer;
import org.sosly.villagetale.item.ItemTypes;
import org.sosly.villagetale.item.LedgerItem;

public class TownHallLedgerGameTest {
    @GameTest(template = "villagetale:empty")
    public static void townHallPreservesOneLedger(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        IVillagesCapability villages = Capabilities.villages(level).orElseThrow(AssertionError::new);
        IVillageCapability village = Capabilities.village(level.getChunkAt(pos)).orElseThrow(AssertionError::new);
        UUID id = villages.createVillage(pos, "Ledger Hall", 1);
        helper.assertTrue(id != null && village.getUUID() == null, "Expected a free village chunk");
        village.setUUID(id);
        village.setName("Ledger Hall");
        ServerPlayer player = new VillagePlayer(level, new GameProfile(UUID.randomUUID(), "Mayor"));
        Villager follower = helper.spawn(EntityTypes.VILLAGER.get(), new BlockPos(1, 1, 1));
        try {
            player.setPos(follower.position());
            follower.setFollowingPlayer(player.getUUID());
            level.setBlockAndUpdate(pos, BlockTypes.TOWNHALL.get().defaultBlockState());
            ItemStack ledger = new ItemStack(ItemTypes.LEDGER.get());
            CustomData.update(DataComponents.CUSTOM_DATA, ledger, data -> data.putString("Note", "Original"));
            player.setItemInHand(InteractionHand.MAIN_HAND, ledger);
            use(player, pos);
            helper.assertFalse(ledger.isEmpty() || follower.getVillage().isPresent(), "Visitor placed the Ledger or assigned a follower");
            village.setPlayerPermission(player.getUUID(), IVillageCapability.Permission.OWNER);
            use(player, pos);
            helper.assertTrue(ledger.isEmpty() && level.getBlockState(pos).getValue(TownHallBlock.HAS_BOOK), "Placement did not transfer the Ledger");
            helper.assertTrue(follower.getVillage().filter(id::equals).isPresent() && follower.getFollowingPlayer().isEmpty(), "Follower was not assigned");
            reload(level, pos);
            ItemStack second = new ItemStack(ItemTypes.LEDGER.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, second);
            use(player, pos);
            helper.assertFalse(second.isEmpty() || LedgerItem.hasVillageLink(second), "Occupied hall accepted another Ledger");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            helper.assertTrue(LedgerAccess.resolve(player, id) == null, "Merely being near a Ledger granted access");
            use(player, pos);
            helper.assertTrue(LedgerAccess.resolve(player, id) == village, "Opening the placed Ledger did not grant access");
            LedgerSession.update(player, LedgerSession.Mode.SURVEYING);
            helper.assertTrue(LedgerSession.surveying(player.getUUID()), "Placed Ledger did not start surveying");
            LedgerSession.update(player, LedgerSession.Mode.BROWSING);
            village.setPlayerPermission(player.getUUID(), IVillageCapability.Permission.NONE);
            player.setShiftKeyDown(true);
            use(player, pos);
            helper.assertTrue(player.getMainHandItem().isEmpty() && LedgerAccess.resolve(player, id) == null, "Revoked owner kept access");
            village.setPlayerPermission(player.getUUID(), IVillageCapability.Permission.OWNER);
            LedgerSession.update(player, LedgerSession.Mode.SURVEYING);
            use(player, pos);
            LedgerSession.tick(player);
            helper.assertFalse(LedgerSession.surveying(player.getUUID()), "Taking the Ledger left a survey active");
            verifyLedger(helper, player.getMainHandItem(), id);
            helper.assertFalse(level.getBlockState(pos).getValue(TownHallBlock.HAS_BOOK), "Retrieval left the book visible");
            player.setShiftKeyDown(false);
            verifyHeldSurvey(helper, player, village);
            use(player, pos);
            use(player, pos);
            LedgerSession.update(player, LedgerSession.Mode.SURVEYING);
            helper.assertTrue(LedgerSession.surveying(player.getUUID()), "Could not restart surveying");
            level.destroyBlock(pos, true);
            LedgerSession.tick(player);
            helper.assertFalse(LedgerSession.surveying(player.getUUID()), "Breaking the hall left a survey active");
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1), item -> item.getItem().is(ItemTypes.LEDGER.get()));
            helper.assertTrue(drops.size() == 1, "Breaking the hall should return exactly one Ledger");
            verifyLedger(helper, drops.get(0).getItem(), id);
            helper.assertTrue(villages.getVillageById(id).getTownHallPos() == null, "Breaking the hall did not clear its position");
        } finally {
            LedgerSession.close(player.getUUID());
            level.removeBlock(pos, false);
            village.getPlayerPermissions().remove(player.getUUID());
            follower.discard();
            village.removeVillagerByUUID(follower.getUUID());
            village.setUUID(null);
            villages.removeVillage(id);
        }
        helper.succeed();
    }

    private static void verifyHeldSurvey(GameTestHelper helper, ServerPlayer player, IVillageCapability village) {
        player.getMainHandItem().use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
        LedgerSession.update(player, LedgerSession.Mode.SURVEYING);
        player.getInventory().selected = 1;
        LedgerSession.tick(player);
        helper.assertTrue(LedgerSession.surveying(player.getUUID()), "Changing slots canceled surveying");
        LedgerSession.update(player, LedgerSession.Mode.BROWSING);
        helper.assertTrue(LedgerAccess.resolve(player, village.getUUID()) == village, "Changing slots blocked the zone form");
        LedgerSession.update(player, LedgerSession.Mode.CLOSED);
        helper.assertTrue(LedgerAccess.resolve(player, village.getUUID()) == null, "Closing the Ledger left access active");
        player.getInventory().selected = 0;
    }

    private static void use(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        level.getBlockState(pos).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hit);
    }

    private static void reload(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        CompoundTag saved = level.getBlockEntity(pos).saveWithFullMetadata(level.registryAccess());
        level.removeBlockEntity(pos);
        level.setBlockEntity(BlockEntity.loadStatic(pos, state, saved, level.registryAccess()));
    }

    private static void verifyLedger(GameTestHelper helper, ItemStack stack, UUID id) {
        helper.assertTrue(stack.is(ItemTypes.LEDGER.get()) && stack.getCount() == 1 && id.equals(LedgerItem.getVillageUUID(stack))
                && "Original".equals(stack.get(DataComponents.CUSTOM_DATA).copyTag().getString("Note")), "Lost the original Ledger, village binding or custom data");
    }
}
