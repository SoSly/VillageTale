package org.sosly.villagetale.entity;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.api.capability.IVillageCapability;
import org.sosly.villagetale.api.capability.IVillagesCapability;
import org.sosly.villagetale.capability.Capabilities;
import org.sosly.villagetale.command.zone.ZoneService;
import org.sosly.villagetale.entity.ai.behavior.SleepInAssignedBed;
import org.sosly.villagetale.helper.HomeBeds;
import org.sosly.villagetale.helper.LedgerSession;
import org.sosly.villagetale.item.ItemTypes;
import org.sosly.villagetale.item.LedgerItem;
import org.sosly.villagetale.zone.Zone;
import org.sosly.villagetale.zone.ZoneRegistry;
import org.sosly.villagetale.zone.shape.Point;
import org.sosly.villagetale.zone.type.Home;

@GameTestHolder(VillageTale.MOD_ID)
@PrefixGameTestTemplate(false)
public class BedAssignmentGameTest {
    @GameTest(template = "empty")
    public static void reassignmentWakesThePreviousOwnerImmediately(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        IVillagesCapability villages = level.getCapability(Capabilities.VILLAGES_CAPABILITY).orElseThrow(AssertionError::new);
        IVillageCapability village = level.getChunkAt(pos).getCapability(Capabilities.VILLAGE_CAPABILITY).orElseThrow(AssertionError::new);
        UUID id = villages.createVillage(pos, "Bed Test", 1);
        helper.assertTrue(id != null && village.getUUID() == null, "Expected an unoccupied village chunk");
        village.setUUID(id);
        village.setName("Bed Test");
        UUID home = UUID.randomUUID();
        Villager first = helper.spawn(EntityTypes.VILLAGER.get(), new BlockPos(1, 1, 1));
        Villager second = helper.spawn(EntityTypes.VILLAGER.get(), new BlockPos(2, 1, 1));
        try {
            BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
            level.setBlock(pos.south(), bed.setValue(BedBlock.PART, BedPart.FOOT), 2);
            level.setBlock(pos, bed.setValue(BedBlock.PART, BedPart.HEAD), 2);
            village.addZone(new Zone(level, home, village, 0, new Point(pos), ZoneRegistry.INSTANCE.type(Home.ID)));
            for (Villager villager : List.of(first, second)) {
                villager.setVillage(id);
                ZoneService.assignVillager(level, id, home, villager);
                HomeBeds.resolve(level, villager);
            }
            helper.assertTrue(pos.equals(first.getHome()) && second.getHome() == null, "Only the first resident should have a bed");
            new SleepInAssignedBed().tryStart(level, first, level.getGameTime());
            helper.assertTrue(first.isSleeping(), "The owner did not fall asleep");
            checkLedger(helper, village, pos);
            helper.assertTrue(first.isSleeping(), "Opening the picker woke the owner");
            village.putResident(village.getResidents().get(second.getUUID()).withBed(pos));
            helper.assertFalse(first.isSleeping() || first.getHome() != null, "Displaced sleeper kept the bed");
            helper.assertTrue(pos.equals(second.getHome()), "New owner did not receive the bed");
            helper.assertFalse(level.getBlockState(pos).getValue(BedBlock.OCCUPIED), "The bed stayed occupied");
        } finally {
            first.discard();
            second.discard();
            village.removeZone(home);
            village.setUUID(null);
            villages.removeVillage(id);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    private static void checkLedger(GameTestHelper helper, IVillageCapability village, BlockPos bed) {
        ServerPlayer mayor = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "Mayor"));
        mayor.setPos(bed.getCenter());
        village.setPlayerPermission(mayor.getUUID(), IVillageCapability.Permission.OWNER);
        ItemStack ledger = new ItemStack(ItemTypes.LEDGER.get());
        LedgerItem.setVillageUUID(ledger, village.getUUID());
        mayor.setItemInHand(InteractionHand.MAIN_HAND, ledger);
        try {
            for (BlockPos clicked : List.of(bed, bed.south())) {
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false);
                ledger.onItemUseFirst(new UseOnContext(mayor, InteractionHand.MAIN_HAND, hit));
                helper.assertTrue(LedgerSession.editingBed(mayor, village.getUUID(), bed), "Ledger did not select the bed head");
                LedgerSession.close(mayor.getUUID());
            }
        } finally {
            LedgerSession.close(mayor.getUUID());
            village.getPlayerPermissions().remove(mayor.getUUID());
        }
    }
}
