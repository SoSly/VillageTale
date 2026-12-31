package org.sosly.villagetale;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.sosly.villagetale.block.TownHallLedgerGameTest;
import org.sosly.villagetale.capability.villages.VillageSimulationGameTest;
import org.sosly.villagetale.entity.BedAssignmentGameTest;
import org.sosly.villagetale.entity.BlacksmithGameTest;
import org.sosly.villagetale.entity.LedgerGameTest;
import org.sosly.villagetale.entity.SmelterGameTest;
import org.sosly.villagetale.entity.VillagerHealthGameTest;
import org.sosly.villagetale.entity.VillagerProfessionGameTest;
import org.sosly.villagetale.entity.ai.navigation.ClimbingGameTest;
import org.sosly.villagetale.menu.ResidentMenuGameTest;

@GameTestHolder(VillageTale.MOD_ID)
@PrefixGameTestTemplate(false)
public class NeoForgeGameTests {
    @GameTest(template = "empty")
    public static void townHallPreservesOneLedger(GameTestHelper helper) {
        TownHallLedgerGameTest.townHallPreservesOneLedger(helper);
    }

    @GameTest(template = "empty")
    public static void conversationWaivesOnlyTheLedgerNotOwnershipOrVillageBounds(GameTestHelper helper) {
        ResidentMenuGameTest.conversationWaivesOnlyTheLedgerNotOwnershipOrVillageBounds(helper);
    }

    @GameTest(template = "empty")
    public static void exchangesUseOnlyRealSlotsAndReturnTheCursorOnClose(GameTestHelper helper) {
        ResidentMenuGameTest.exchangesUseOnlyRealSlotsAndReturnTheCursorOnClose(helper);
    }

    @GameTest(template = "empty")
    public static void smithLessonsReturnInputsOnInterruptAndSuccess(GameTestHelper helper) {
        ResidentMenuGameTest.smithLessonsReturnInputsOnInterruptAndSuccess(helper);
    }

    @GameTest(template = "empty")
    public static void smithySeparatesForgingFromUpgrades(GameTestHelper helper) {
        BlacksmithGameTest.smithySeparatesForgingFromUpgrades(helper);
    }

    @GameTest(template = "empty")
    public static void blacksmithLearnsGearWithoutTakingOtherTradesRecipes(GameTestHelper helper) {
        BlacksmithGameTest.blacksmithLearnsGearWithoutTakingOtherTradesRecipes(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 450)
    public static void charcoalRequiresFurnaceFuel(GameTestHelper helper) {
        SmelterGameTest.charcoalRequiresFurnaceFuel(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 450)
    public static void ironRequiresBlastFurnaceFuel(GameTestHelper helper) {
        SmelterGameTest.ironRequiresBlastFurnaceFuel(helper);
    }

    @GameTest(template = "empty")
    public static void unloadedResidentReceivesLedgerEditsWhenItReturns(GameTestHelper helper) {
        LedgerGameTest.unloadedResidentReceivesLedgerEditsWhenItReturns(helper);
    }

    @GameTest(template = "empty")
    public static void reassignmentWakesThePreviousOwnerImmediately(GameTestHelper helper) {
        BedAssignmentGameTest.reassignmentWakesThePreviousOwnerImmediately(helper);
    }

    @GameTest(template = "empty")
    public static void recruitsStartAtFullHealth(GameTestHelper helper) {
        VillagerHealthGameTest.recruitsStartAtFullHealth(helper);
    }

    @GameTest(template = "empty")
    public static void enduranceGainRaisesBothHealthValuesAndSurvivesReload(GameTestHelper helper) {
        VillagerHealthGameTest.enduranceGainRaisesBothHealthValuesAndSurvivesReload(helper);
    }

    @GameTest(template = "empty")
    public static void otherStatGainsDoNotChangeHealth(GameTestHelper helper) {
        VillagerHealthGameTest.otherStatGainsDoNotChangeHealth(helper);
    }

    @GameTest(template = "empty")
    public static void onlyChangingProfessionClearsRecipes(GameTestHelper helper) {
        VillagerProfessionGameTest.onlyChangingProfessionClearsRecipes(helper);
    }

    @GameTest(template = "empty", batch = "climbing", skyAccess = true, timeoutTicks = 200)
    public static void ladderRoundTrip(GameTestHelper helper) {
        ClimbingGameTest.ladderRoundTrip(helper);
    }

    @GameTest(template = "empty", batch = "climbing", skyAccess = true, timeoutTicks = 200)
    public static void vineRoundTrip(GameTestHelper helper) {
        ClimbingGameTest.vineRoundTrip(helper);
    }

    @GameTest(template = "empty", batch = "climbing", skyAccess = true, timeoutTicks = 200)
    public static void scaffoldingRoundTrip(GameTestHelper helper) {
        ClimbingGameTest.scaffoldingRoundTrip(helper);
    }

    @GameTest(template = "empty", batch = "climbing", skyAccess = true, timeoutTicks = 200)
    public static void descendThroughScaffoldingTop(GameTestHelper helper) {
        ClimbingGameTest.descendThroughScaffoldingTop(helper);
    }

    @GameTest(template = "empty", batch = "climbing", skyAccess = true)
    public static void missingRungAndBlockedHeadroomPreventClimbing(GameTestHelper helper) {
        ClimbingGameTest.missingRungAndBlockedHeadroomPreventClimbing(helper);
    }

    @GameTest(template = "empty", batch = "village_simulation", timeoutTicks = 400)
    public static void vanillaForceLoadActivatesAndReleasesTheOppositeCorner(GameTestHelper helper) {
        VillageSimulationGameTest.vanillaForceLoadActivatesAndReleasesTheOppositeCorner(helper);
    }
}
