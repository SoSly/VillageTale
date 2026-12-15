package org.sosly.villagetale.entity;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.data.VillagerActivity;

@GameTestHolder(VillageTale.MOD_ID)
@PrefixGameTestTemplate(false)
public class VillagerHealthGameTest {
    private static final String TEMPLATE = "empty";
    private static final BlockPos SLEEP_POS = new BlockPos(1, 1, 1);
    private static final ResourceLocation TEST_WORK = new ResourceLocation(VillageTale.MOD_ID, "test_work");

    @GameTest(template = TEMPLATE)
    public static void recruitsStartAtFullHealth(GameTestHelper helper) {
        Villager villager = createVillager(helper);
        helper.assertTrue(villager.getStats().getEndurance() == 1, "Recruits must start at Endurance 1");
        assertHealth(helper, villager, 21.0F, 21.0F);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void enduranceGainRaisesBothHealthValuesAndSurvivesReload(GameTestHelper helper) {
        Villager villager = createVillager(helper);
        CompoundTag startingData = new CompoundTag();
        villager.addAdditionalSaveData(startingData);
        startingData.getCompound("Stats").putInt("Endurance", 19);
        villager.readAdditionalSaveData(startingData);
        assertHealth(helper, villager, 21.0F, 39.0F);

        villager.setHealth(30.0F);
        gainStat(helper, villager, VillagerActivity.HUNGER_GAINED);
        helper.assertTrue(villager.getStats().getEndurance() == 20, "Endurance must reach 20 after the gain");
        assertHealth(helper, villager, 31.0F, 40.0F);

        CompoundTag saved = new CompoundTag();
        villager.addAdditionalSaveData(saved);
        Villager reloaded = createVillager(helper);
        reloaded.readAdditionalSaveData(saved);
        assertHealth(helper, reloaded, 31.0F, 40.0F);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void otherStatGainsDoNotChangeHealth(GameTestHelper helper) {
        Villager physique = createVillager(helper);
        physique.setHealth(15.0F);
        gainStat(helper, physique, VillagerActivity.ITEMS_CARRIED);
        helper.assertTrue(physique.getStats().getPhysique() == 2, "Physique must reach 2 after the gain");
        assertHealth(helper, physique, 15.0F, 21.0F);

        Villager intellect = createVillager(helper);
        intellect.setHealth(15.0F);
        gainStat(helper, intellect, VillagerActivity.DIFFICULTY);
        helper.assertTrue(intellect.getStats().getIntellect() == 2, "Intellect must reach 2 after the gain");
        assertHealth(helper, intellect, 15.0F, 21.0F);
        helper.succeed();
    }

    private static Villager createVillager(GameTestHelper helper) {
        return EntityTypes.VILLAGER.get().create(helper.getLevel());
    }

    private static void gainStat(GameTestHelper helper, Villager villager, String activity) {
        villager.getActivityTotals().record(new VillagerActivity(VillagerActivity.Type.BEHAVIOR_STOP,
                helper.getLevel().getGameTime(), TEST_WORK, villager.getUUID(), Map.of(activity, 10_000)));
        villager.startSleeping(helper.absolutePos(SLEEP_POS));
    }

    private static void assertHealth(GameTestHelper helper, Villager villager, float health, float maxHealth) {
        helper.assertTrue(villager.getHealth() == health, "Expected " + health + " HP, got " + villager.getHealth());
        helper.assertTrue(villager.getMaxHealth() == maxHealth,
                "Expected " + maxHealth + " max HP, got " + villager.getMaxHealth());
    }
}
