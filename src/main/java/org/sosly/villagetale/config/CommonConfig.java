package org.sosly.villagetale.config;

import java.util.Objects;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.data.VillagerStats;

@Mod.EventBusSubscriber(modid = VillageTale.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class CommonConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    static {
        BUILDER.push("Village Tale Config");

        BUILDER.push("General Village Settings");
    }

    private static final ForgeConfigSpec.IntValue DEFAULT_SQUADIUS = BUILDER
            .comment("Default village squadius (radius in chunks). Village boundary = (2 * squadius + 1)^2 chunks")
            .defineInRange("defaultSquadius", 3, 1, 16);

    private static final int DEFAULT_PRODUCTION_STOCK_REFRESH_INTERVAL = 200;
    private static final ForgeConfigSpec.IntValue PRODUCTION_STOCK_REFRESH_INTERVAL = BUILDER
            .comment("Ticks between village stock counts for production goals")
            .defineInRange("productionStockRefreshInterval", DEFAULT_PRODUCTION_STOCK_REFRESH_INTERVAL, 1, Integer.MAX_VALUE);

    private static final ForgeConfigSpec.IntValue MIN_VILLAGE_DISTANCE = BUILDER
            .comment("Minimum distance between villages in chunks")
            .defineInRange("minVillageDistance", 32, 32, Integer.MAX_VALUE);

    static {
        BUILDER.pop();
        BUILDER.push("Villager Settings");
    }

    private static final int DEFAULT_VILLAGER_EVENT_LOG_CAPACITY = 200;
    private static final ForgeConfigSpec.IntValue VILLAGER_EVENT_LOG_CAPACITY = BUILDER
            .comment("Maximum number of recent events kept in each villager's activity log")
            .defineInRange("villagerEventLogCapacity", DEFAULT_VILLAGER_EVENT_LOG_CAPACITY, 10, Integer.MAX_VALUE);

    private static final int DEFAULT_TOOL_REPLACEMENT_PERCENT = 20;
    private static final ForgeConfigSpec.IntValue TOOL_REPLACEMENT_PERCENT = BUILDER
            .comment("Remaining durability percentage at which workers request a replacement tool")
            .defineInRange("toolReplacementPercent", DEFAULT_TOOL_REPLACEMENT_PERCENT, 0, 100);

    private static final int DEFAULT_INVENTORY_SCALE = 3;
    private static final ForgeConfigSpec.IntValue INVENTORY_SCALE = BUILDER
            .comment("Physique points per additional general inventory slot")
            .defineInRange("inventoryScale", DEFAULT_INVENTORY_SCALE, 1, Integer.MAX_VALUE);

    private static final int DEFAULT_RECIPE_CAPACITY_MULTIPLIER = 1;
    private static final ForgeConfigSpec.IntValue RECIPE_CAPACITY_MULTIPLIER = BUILDER
            .comment("Number of recipes a villager can learn per Intellect point")
            .defineInRange("recipeCapacityMultiplier", DEFAULT_RECIPE_CAPACITY_MULTIPLIER, 1, Integer.MAX_VALUE);

    private static final int DEFAULT_UNIQUE_MULTIPLIER = 10;
    private static final double DEFAULT_INTELLECT_MULTIPLIER = 2.5;
    private static final ForgeConfigSpec.IntValue UNIQUE_MULTIPLIER = BUILDER
            .comment("Crafting difficulty added per unique recipe ingredient")
            .defineInRange("uniqueMultiplier", DEFAULT_UNIQUE_MULTIPLIER, 0, Integer.MAX_VALUE);
    private static final ForgeConfigSpec.DoubleValue INTELLECT_MULTIPLIER = BUILDER
            .comment("Crafting success percentage points gained per Intellect point")
            .defineInRange("intellectMultiplier", DEFAULT_INTELLECT_MULTIPLIER, 0.0, Double.MAX_VALUE);

    private static final int MIN_ITEM_HANDLING_DURATION = 5;
    private static final int DEFAULT_BASE_ITEM_HANDLING_DURATION = 40;
    private static final int DEFAULT_INTELLECT_SPEED_RATE = 1;
    private static final ForgeConfigSpec.IntValue BASE_ITEM_HANDLING_DURATION = BUILDER
            .comment("Ticks per crafting or workstation handling action before Intellect reduction")
            .defineInRange("baseItemHandlingDuration", DEFAULT_BASE_ITEM_HANDLING_DURATION, 0, Integer.MAX_VALUE);
    private static final ForgeConfigSpec.IntValue INTELLECT_SPEED_RATE = BUILDER
            .comment("Ticks removed per Intellect point, down to a minimum of 5 ticks per action")
            .defineInRange("intellectSpeedRate", DEFAULT_INTELLECT_SPEED_RATE, 0, Integer.MAX_VALUE);

    private static final int DEFAULT_SIMPLE_TASK_DIFFICULTY = 10;
    private static final int DEFAULT_TREE_DIFFICULTY_MULTIPLIER = 1;
    private static final int DEFAULT_BASE_ACTION_DURATION = 40;
    private static final int DEFAULT_PHYSIQUE_SPEED_RATE = 1;
    private static final ForgeConfigSpec.IntValue SIMPLE_TASK_DIFFICULTY = BUILDER
            .comment("Difficulty of harvesting, tilling, fishing, slaughtering and tending animals")
            .defineInRange("simpleTaskDifficulty", DEFAULT_SIMPLE_TASK_DIFFICULTY, 0, Integer.MAX_VALUE);
    private static final ForgeConfigSpec.IntValue TREE_DIFFICULTY_MULTIPLIER = BUILDER
            .comment("Tree chopping difficulty per log")
            .defineInRange("treeDifficultyMultiplier", DEFAULT_TREE_DIFFICULTY_MULTIPLIER, 0, Integer.MAX_VALUE);
    private static final ForgeConfigSpec.IntValue BASE_ACTION_DURATION = BUILDER
            .comment("Ticks per physical work action before Physique reduction, excluding mining and tree chopping")
            .defineInRange("baseActionDuration", DEFAULT_BASE_ACTION_DURATION, 0, Integer.MAX_VALUE);
    private static final ForgeConfigSpec.IntValue PHYSIQUE_SPEED_RATE = BUILDER
            .comment("Ticks removed from each physical work action per Physique point, excluding mining and tree chopping")
            .defineInRange("physiqueSpeedRate", DEFAULT_PHYSIQUE_SPEED_RATE, 0, Integer.MAX_VALUE);

    private static final double DEFAULT_ENDURANCE_EXHAUSTION_MULTIPLIER = 1.0;
    private static final double DEFAULT_ENDURANCE_REDUCTION_RATE = 0.03;

    private static final ForgeConfigSpec.ConfigValue<Object> ENDURANCE_EXHAUSTION_MULTIPLIER = BUILDER
            .comment("Base villager exhaustion multiplier before Endurance reduction",
                    "Must be finite, nonnegative, and at least max Endurance times enduranceReductionRate")
            .define("enduranceExhaustionMultiplier", DEFAULT_ENDURANCE_EXHAUSTION_MULTIPLIER, Objects::nonNull);
    private static final ForgeConfigSpec.ConfigValue<Object> ENDURANCE_REDUCTION_RATE = BUILDER
            .comment("Amount subtracted from the exhaustion multiplier per point of Endurance; must be finite and nonnegative")
            .define("enduranceReductionRate", DEFAULT_ENDURANCE_REDUCTION_RATE, Objects::nonNull);

    private static final int DEFAULT_BASE_BREAK_INTERVAL = 600;
    private static final double DEFAULT_BREAK_BASE_MULTIPLIER = 1.0;
    private static final double DEFAULT_BREAK_SCALING_FACTOR = 1.47;
    private static final int DEFAULT_BREAK_DURATION = 300;
    private static final ForgeConfigSpec.IntValue BASE_BREAK_INTERVAL = BUILDER
            .comment("Base ticks between work breaks before Endurance scaling")
            .defineInRange("baseBreakInterval", DEFAULT_BASE_BREAK_INTERVAL, 1, Integer.MAX_VALUE);
    private static final ForgeConfigSpec.DoubleValue BREAK_BASE_MULTIPLIER = BUILDER
            .comment("Break interval multiplier at Endurance 1")
            .defineInRange("breakBaseMultiplier", DEFAULT_BREAK_BASE_MULTIPLIER, 0.0, Double.MAX_VALUE);
    private static final ForgeConfigSpec.DoubleValue BREAK_SCALING_FACTOR = BUILDER
            .comment("Extra break interval multiplier per square root of Endurance above 1")
            .defineInRange("breakScalingFactor", DEFAULT_BREAK_SCALING_FACTOR, 0.0, Double.MAX_VALUE);
    private static final ForgeConfigSpec.IntValue BREAK_DURATION = BUILDER
            .comment("Ticks spent on each work break, excluding travel back to the mine entrance")
            .defineInRange("breakDuration", DEFAULT_BREAK_DURATION, 1, Integer.MAX_VALUE);

    private static final double DEFAULT_PHYSIQUE_GAIN_WEIGHT = 0.5;
    private static final double DEFAULT_INTELLECT_GAIN_WEIGHT = 1.0;
    private static final double DEFAULT_ENDURANCE_GAIN_WEIGHT = 2.0;
    private static final int DEFAULT_STAT_GAIN_DIFFICULTY = 4;

    private static final ForgeConfigSpec.DoubleValue PHYSIQUE_GAIN_WEIGHT = BUILDER
            .comment("Physique progression weight per item carried")
            .defineInRange("physiqueGainWeight", DEFAULT_PHYSIQUE_GAIN_WEIGHT, 0.0, 100.0);
    private static final ForgeConfigSpec.DoubleValue INTELLECT_GAIN_WEIGHT = BUILDER
            .comment("Intellect progression weight per point of completed recipe difficulty")
            .defineInRange("intellectGainWeight", DEFAULT_INTELLECT_GAIN_WEIGHT, 0.0, 100.0);
    private static final ForgeConfigSpec.DoubleValue ENDURANCE_GAIN_WEIGHT = BUILDER
            .comment("Endurance progression weight per point of work exhaustion gained")
            .defineInRange("enduranceGainWeight", DEFAULT_ENDURANCE_GAIN_WEIGHT, 0.0, 100.0);
    private static final ForgeConfigSpec.IntValue STAT_GAIN_DIFFICULTY = BUILDER
            .comment("Divisor for the nightly stat gain chance; higher values make gains rarer")
            .defineInRange("statGainDifficulty", DEFAULT_STAT_GAIN_DIFFICULTY, 1, Integer.MAX_VALUE);

    private static final ForgeConfigSpec.DoubleValue COLLECTION_DISTANCE = BUILDER
            .comment("The range at which villagers can collect items off the ground")
            .defineInRange("collectionDistance", 2.5d, 1, 16);
    private static final ForgeConfigSpec.DoubleValue INTERACTION_DISTANCE = BUILDER
            .comment("The range at which villagers can interact with blocks.")
            .defineInRange("interactionDistance", 4.5d, 2, 10);
    private static final ForgeConfigSpec.DoubleValue SCAN_RADIUS = BUILDER
            .comment("The range villagers will scan for dropped items or in storage containers")
            .defineInRange("scanRadius", 16d, 4, 32);

    private static final ForgeConfigSpec.IntValue MILK_COOLDOWN_TICKS = BUILDER
            .comment("Cooldown in ticks before a cow can be milked again (20 ticks = 1 second)")
            .defineInRange("milkCooldownTicks", 12000, 1200, 48000);

    private static final ForgeConfigSpec.IntValue PLUCK_COOLDOWN_TICKS = BUILDER
            .comment("Cooldown in ticks before a chicken can be plucked again (20 ticks = 1 second)")
            .defineInRange("pluckCooldownTicks", 12000, 1200, 48000);

    static {
        BUILDER.pop();
        BUILDER.pop();
    }

    public static ForgeConfigSpec build() {
        return BUILDER.build();
    }

    // Runtime Values
    public static double collectionDistance;
    public static int defaultSquadius;
    public static double interactionDistance;
    public static int milkCooldownTicks;
    public static int minVillageDistance;
    public static volatile int productionStockRefreshInterval = DEFAULT_PRODUCTION_STOCK_REFRESH_INTERVAL;
    public static int pluckCooldownTicks;
    public static double scanRadius;
    public static int villagerEventLogCapacity = DEFAULT_VILLAGER_EVENT_LOG_CAPACITY;
    public static volatile int inventoryScale = DEFAULT_INVENTORY_SCALE;
    public static volatile int toolReplacementPercent = DEFAULT_TOOL_REPLACEMENT_PERCENT;
    public static volatile int recipeCapacityMultiplier = DEFAULT_RECIPE_CAPACITY_MULTIPLIER;
    public static volatile int uniqueMultiplier = DEFAULT_UNIQUE_MULTIPLIER;
    public static volatile double intellectMultiplier = DEFAULT_INTELLECT_MULTIPLIER;
    public static volatile int baseItemHandlingDuration = DEFAULT_BASE_ITEM_HANDLING_DURATION;
    public static volatile int intellectSpeedRate = DEFAULT_INTELLECT_SPEED_RATE;
    public static volatile int simpleTaskDifficulty = DEFAULT_SIMPLE_TASK_DIFFICULTY;
    public static volatile int treeDifficultyMultiplier = DEFAULT_TREE_DIFFICULTY_MULTIPLIER;
    public static volatile int baseActionDuration = DEFAULT_BASE_ACTION_DURATION;
    public static volatile int physiqueSpeedRate = DEFAULT_PHYSIQUE_SPEED_RATE;
    public static volatile int baseBreakInterval = DEFAULT_BASE_BREAK_INTERVAL;
    public static volatile double breakBaseMultiplier = DEFAULT_BREAK_BASE_MULTIPLIER;
    public static volatile double breakScalingFactor = DEFAULT_BREAK_SCALING_FACTOR;
    public static volatile int breakDuration = DEFAULT_BREAK_DURATION;
    public static double physiqueGainWeight = DEFAULT_PHYSIQUE_GAIN_WEIGHT;
    public static double intellectGainWeight = DEFAULT_INTELLECT_GAIN_WEIGHT;
    public static double enduranceGainWeight = DEFAULT_ENDURANCE_GAIN_WEIGHT;
    public static int statGainDifficulty = DEFAULT_STAT_GAIN_DIFFICULTY;
    private static volatile EnduranceExhaustion enduranceExhaustion = new EnduranceExhaustion(
            DEFAULT_ENDURANCE_EXHAUSTION_MULTIPLIER, DEFAULT_ENDURANCE_REDUCTION_RATE);

    public static int itemHandlingDurationFor(int intellect) {
        long reduction = (long) intellect * intellectSpeedRate;
        return (int) Math.max(MIN_ITEM_HANDLING_DURATION, baseItemHandlingDuration - reduction);
    }

    public static double breakIntervalFor(int endurance) {
        return baseBreakInterval * (breakBaseMultiplier + Math.sqrt(endurance - 1) * breakScalingFactor);
    }

    public static double exhaustionMultiplierFor(int endurance) {
        return enduranceExhaustion.multiplierFor(endurance);
    }

    @SubscribeEvent
    static void onLoad(final ModConfigEvent event) {
        collectionDistance = COLLECTION_DISTANCE.get();
        defaultSquadius = DEFAULT_SQUADIUS.get();
        interactionDistance = INTERACTION_DISTANCE.get();
        milkCooldownTicks = MILK_COOLDOWN_TICKS.get();
        minVillageDistance = MIN_VILLAGE_DISTANCE.get();
        productionStockRefreshInterval = PRODUCTION_STOCK_REFRESH_INTERVAL.get();
        pluckCooldownTicks = PLUCK_COOLDOWN_TICKS.get();
        scanRadius = SCAN_RADIUS.get();
        villagerEventLogCapacity = VILLAGER_EVENT_LOG_CAPACITY.get();
        inventoryScale = INVENTORY_SCALE.get();
        toolReplacementPercent = TOOL_REPLACEMENT_PERCENT.get();
        recipeCapacityMultiplier = RECIPE_CAPACITY_MULTIPLIER.get();
        uniqueMultiplier = UNIQUE_MULTIPLIER.get();
        intellectMultiplier = INTELLECT_MULTIPLIER.get();
        baseItemHandlingDuration = BASE_ITEM_HANDLING_DURATION.get();
        intellectSpeedRate = INTELLECT_SPEED_RATE.get();
        simpleTaskDifficulty = SIMPLE_TASK_DIFFICULTY.get();
        treeDifficultyMultiplier = TREE_DIFFICULTY_MULTIPLIER.get();
        baseActionDuration = BASE_ACTION_DURATION.get();
        physiqueSpeedRate = PHYSIQUE_SPEED_RATE.get();
        baseBreakInterval = BASE_BREAK_INTERVAL.get();
        breakBaseMultiplier = BREAK_BASE_MULTIPLIER.get();
        breakScalingFactor = BREAK_SCALING_FACTOR.get();
        breakDuration = BREAK_DURATION.get();
        physiqueGainWeight = PHYSIQUE_GAIN_WEIGHT.get();
        intellectGainWeight = INTELLECT_GAIN_WEIGHT.get();
        enduranceGainWeight = ENDURANCE_GAIN_WEIGHT.get();
        statGainDifficulty = STAT_GAIN_DIFFICULTY.get();
        loadEnduranceExhaustion();
    }

    private static void loadEnduranceExhaustion() {
        Object multiplier = ENDURANCE_EXHAUSTION_MULTIPLIER.get();
        Object rate = ENDURANCE_REDUCTION_RATE.get();
        if (multiplier instanceof Number base && rate instanceof Number reduction) {
            EnduranceExhaustion settings = new EnduranceExhaustion(base.doubleValue(), reduction.doubleValue());
            if (settings.isValid()) {
                enduranceExhaustion = settings;
                return;
            }
        }

        VillageTale.LOGGER.error("Rejected enduranceExhaustionMultiplier={} and enduranceReductionRate={}: "
                + "both must be finite nonnegative numbers, and the multiplier must be at least {} times the rate. "
                + "Keeping the last valid settings.", multiplier, rate, VillagerStats.MAX_STAT_VALUE);
    }

    private record EnduranceExhaustion(double multiplier, double rate) {
        private boolean isValid() {
            return Double.isFinite(multiplier) && multiplier >= 0.0
                    && Double.isFinite(rate) && rate >= 0.0
                    && multiplierFor(VillagerStats.MAX_STAT_VALUE) >= 0.0;
        }

        private double multiplierFor(int endurance) {
            return multiplier - endurance * rate;
        }
    }
}
