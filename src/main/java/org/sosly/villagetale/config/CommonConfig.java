package org.sosly.villagetale.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.ConfigSpec;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.sosly.villagetale.VillageTale;
import org.sosly.villagetale.data.VillagerStats;

public final class CommonConfig {
    private static final String GENERAL = "Village Tale Config.General Village Settings.";
    private static final String VILLAGER = "Village Tale Config.Villager Settings.";
    private static final Map<String, String> COMMENTS = new LinkedHashMap<>();
    private static CommentedFileConfig file;
    private static final int DEFAULT_PRODUCTION_STOCK_REFRESH_INTERVAL = 200;
    private static final int DEFAULT_VILLAGER_EVENT_LOG_CAPACITY = 200;
    private static final int DEFAULT_TOOL_REPLACEMENT_PERCENT = 20;
    private static final int DEFAULT_INVENTORY_SCALE = 3;
    private static final int DEFAULT_RECIPE_CAPACITY_MULTIPLIER = 1;
    private static final int DEFAULT_UNIQUE_MULTIPLIER = 10;
    private static final double DEFAULT_INTELLECT_MULTIPLIER = 2.5;
    private static final int MIN_ITEM_HANDLING_DURATION = 5;
    private static final int DEFAULT_BASE_ITEM_HANDLING_DURATION = 40;
    private static final int DEFAULT_INTELLECT_SPEED_RATE = 1;
    private static final int DEFAULT_SIMPLE_TASK_DIFFICULTY = 10;
    private static final int DEFAULT_TREE_DIFFICULTY_MULTIPLIER = 1;
    private static final int DEFAULT_BASE_ACTION_DURATION = 40;
    private static final int DEFAULT_PHYSIQUE_SPEED_RATE = 1;
    private static final double DEFAULT_ENDURANCE_EXHAUSTION_MULTIPLIER = 1.0;
    private static final double DEFAULT_ENDURANCE_REDUCTION_RATE = 0.03;
    private static final int DEFAULT_BASE_BREAK_INTERVAL = 600;
    private static final double DEFAULT_BREAK_BASE_MULTIPLIER = 1.0;
    private static final double DEFAULT_BREAK_SCALING_FACTOR = 1.47;
    private static final int DEFAULT_BREAK_DURATION = 300;
    private static final double DEFAULT_PHYSIQUE_GAIN_WEIGHT = 0.5;
    private static final double DEFAULT_INTELLECT_GAIN_WEIGHT = 1.0;
    private static final double DEFAULT_ENDURANCE_GAIN_WEIGHT = 2.0;
    private static final int DEFAULT_STAT_GAIN_DIFFICULTY = 4;

    private static final ConfigSpec SPEC = build();

    private CommonConfig() {}

    public static void init(Path directory) {
        file = CommentedFileConfig.builder(directory.resolve("villagetale-common.toml"))
                .sync().autoreload().onAutoReload(() -> onLoad(file)).build();
        file.load();
        onLoad(file);
        file.save();
    }

    static ConfigSpec build() {
        ConfigSpec spec = new ConfigSpec();
        COMMENTS.put(GENERAL + "defaultSquadius", "Default village squadius (radius in chunks). Village boundary = (2 * squadius + 1)^2 chunks");
        spec.defineInRange(GENERAL + "defaultSquadius", 3, 1, 16);
        COMMENTS.put(GENERAL + "productionStockRefreshInterval", "Ticks between village stock counts for production goals");
        spec.defineInRange(GENERAL + "productionStockRefreshInterval", DEFAULT_PRODUCTION_STOCK_REFRESH_INTERVAL, 1, Integer.MAX_VALUE);
        COMMENTS.put(GENERAL + "minVillageDistance", "Minimum distance between villages in chunks");
        spec.defineInRange(GENERAL + "minVillageDistance", 32, 32, Integer.MAX_VALUE);
        COMMENTS.put(VILLAGER + "villagerEventLogCapacity", "Maximum number of recent events kept in each villager's activity log");
        spec.defineInRange(VILLAGER + "villagerEventLogCapacity", DEFAULT_VILLAGER_EVENT_LOG_CAPACITY, 10, Integer.MAX_VALUE);
        COMMENTS.put(VILLAGER + "toolReplacementPercent", "Remaining durability percentage at which workers request a replacement tool");
        spec.defineInRange(VILLAGER + "toolReplacementPercent", DEFAULT_TOOL_REPLACEMENT_PERCENT, 0, 100);
        COMMENTS.put(VILLAGER + "inventoryScale", "Physique points per additional general inventory slot");
        spec.defineInRange(VILLAGER + "inventoryScale", DEFAULT_INVENTORY_SCALE, 1, Integer.MAX_VALUE);
        COMMENTS.put(VILLAGER + "recipeCapacityMultiplier", "Number of recipes a villager can learn per Intellect point");
        spec.defineInRange(VILLAGER + "recipeCapacityMultiplier", DEFAULT_RECIPE_CAPACITY_MULTIPLIER, 1, Integer.MAX_VALUE);
        COMMENTS.put(VILLAGER + "uniqueMultiplier", "Crafting difficulty added per unique recipe ingredient");
        spec.defineInRange(VILLAGER + "uniqueMultiplier", DEFAULT_UNIQUE_MULTIPLIER, 0, Integer.MAX_VALUE);
        COMMENTS.put(VILLAGER + "intellectMultiplier", "Crafting success percentage points gained per Intellect point");
        spec.define(VILLAGER + "intellectMultiplier", DEFAULT_INTELLECT_MULTIPLIER,
                value -> value instanceof Number number && number.doubleValue() >= 0.0 && number.doubleValue() <= Double.MAX_VALUE);
        COMMENTS.put(VILLAGER + "baseItemHandlingDuration", "Ticks per crafting or workstation handling action before Intellect reduction");
        spec.defineInRange(VILLAGER + "baseItemHandlingDuration", DEFAULT_BASE_ITEM_HANDLING_DURATION, 0, Integer.MAX_VALUE);
        COMMENTS.put(VILLAGER + "intellectSpeedRate", "Ticks removed per Intellect point, down to a minimum of 5 ticks per action");
        spec.defineInRange(VILLAGER + "intellectSpeedRate", DEFAULT_INTELLECT_SPEED_RATE, 0, Integer.MAX_VALUE);
        COMMENTS.put(VILLAGER + "simpleTaskDifficulty", "Difficulty of harvesting, tilling, fishing, slaughtering and tending animals");
        spec.defineInRange(VILLAGER + "simpleTaskDifficulty", DEFAULT_SIMPLE_TASK_DIFFICULTY, 0, Integer.MAX_VALUE);
        COMMENTS.put(VILLAGER + "treeDifficultyMultiplier", "Tree chopping difficulty per log");
        spec.defineInRange(VILLAGER + "treeDifficultyMultiplier", DEFAULT_TREE_DIFFICULTY_MULTIPLIER, 0, Integer.MAX_VALUE);
        COMMENTS.put(VILLAGER + "baseActionDuration", "Ticks per physical work action before Physique reduction, excluding mining and tree chopping");
        spec.defineInRange(VILLAGER + "baseActionDuration", DEFAULT_BASE_ACTION_DURATION, 0, Integer.MAX_VALUE);
        COMMENTS.put(VILLAGER + "physiqueSpeedRate", "Ticks removed from each physical work action per Physique point, excluding mining and tree chopping");
        spec.defineInRange(VILLAGER + "physiqueSpeedRate", DEFAULT_PHYSIQUE_SPEED_RATE, 0, Integer.MAX_VALUE);
        COMMENTS.put(VILLAGER + "enduranceExhaustionMultiplier", "Base villager exhaustion multiplier before Endurance reduction Must be finite, nonnegative, and at least max Endurance times enduranceReductionRate");
        spec.define(VILLAGER + "enduranceExhaustionMultiplier", DEFAULT_ENDURANCE_EXHAUSTION_MULTIPLIER, Objects::nonNull);
        COMMENTS.put(VILLAGER + "enduranceReductionRate", "Amount subtracted from the exhaustion multiplier per point of Endurance; must be finite and nonnegative");
        spec.define(VILLAGER + "enduranceReductionRate", DEFAULT_ENDURANCE_REDUCTION_RATE, Objects::nonNull);
        COMMENTS.put(VILLAGER + "baseBreakInterval", "Base ticks between work breaks before Endurance scaling");
        spec.defineInRange(VILLAGER + "baseBreakInterval", DEFAULT_BASE_BREAK_INTERVAL, 1, Integer.MAX_VALUE);
        COMMENTS.put(VILLAGER + "breakBaseMultiplier", "Break interval multiplier at Endurance 1");
        spec.define(VILLAGER + "breakBaseMultiplier", DEFAULT_BREAK_BASE_MULTIPLIER,
                value -> value instanceof Number number && number.doubleValue() >= 0.0 && number.doubleValue() <= Double.MAX_VALUE);
        COMMENTS.put(VILLAGER + "breakScalingFactor", "Extra break interval multiplier per square root of Endurance above 1");
        spec.define(VILLAGER + "breakScalingFactor", DEFAULT_BREAK_SCALING_FACTOR,
                value -> value instanceof Number number && number.doubleValue() >= 0.0 && number.doubleValue() <= Double.MAX_VALUE);
        COMMENTS.put(VILLAGER + "breakDuration", "Ticks spent on each work break, excluding travel back to the mine entrance");
        spec.defineInRange(VILLAGER + "breakDuration", DEFAULT_BREAK_DURATION, 1, Integer.MAX_VALUE);
        COMMENTS.put(VILLAGER + "physiqueGainWeight", "Physique progression weight per item carried");
        spec.define(VILLAGER + "physiqueGainWeight", DEFAULT_PHYSIQUE_GAIN_WEIGHT,
                value -> value instanceof Number number && number.doubleValue() >= 0.0 && number.doubleValue() <= 100.0);
        COMMENTS.put(VILLAGER + "intellectGainWeight", "Intellect progression weight per point of completed recipe difficulty");
        spec.define(VILLAGER + "intellectGainWeight", DEFAULT_INTELLECT_GAIN_WEIGHT,
                value -> value instanceof Number number && number.doubleValue() >= 0.0 && number.doubleValue() <= 100.0);
        COMMENTS.put(VILLAGER + "enduranceGainWeight", "Endurance progression weight per point of work exhaustion gained");
        spec.define(VILLAGER + "enduranceGainWeight", DEFAULT_ENDURANCE_GAIN_WEIGHT,
                value -> value instanceof Number number && number.doubleValue() >= 0.0 && number.doubleValue() <= 100.0);
        COMMENTS.put(VILLAGER + "statGainDifficulty", "Divisor for the nightly stat gain chance; higher values make gains rarer");
        spec.defineInRange(VILLAGER + "statGainDifficulty", DEFAULT_STAT_GAIN_DIFFICULTY, 1, Integer.MAX_VALUE);
        COMMENTS.put(VILLAGER + "collectionDistance", "The range at which villagers can collect items off the ground");
        spec.define(VILLAGER + "collectionDistance", 2.5d,
                value -> value instanceof Number number && number.doubleValue() >= 1 && number.doubleValue() <= 16);
        COMMENTS.put(VILLAGER + "interactionDistance", "The range at which villagers can interact with blocks.");
        spec.define(VILLAGER + "interactionDistance", 4.5d,
                value -> value instanceof Number number && number.doubleValue() >= 2 && number.doubleValue() <= 10);
        COMMENTS.put(VILLAGER + "scanRadius", "The range villagers will scan for dropped items or in storage containers");
        spec.define(VILLAGER + "scanRadius", 16d,
                value -> value instanceof Number number && number.doubleValue() >= 4 && number.doubleValue() <= 32);
        COMMENTS.put(VILLAGER + "milkCooldownTicks", "Cooldown in ticks before a cow can be milked again (20 ticks = 1 second)");
        spec.defineInRange(VILLAGER + "milkCooldownTicks", 12000, 1200, 48000);
        COMMENTS.put(VILLAGER + "pluckCooldownTicks", "Cooldown in ticks before a chicken can be plucked again (20 ticks = 1 second)");
        spec.defineInRange(VILLAGER + "pluckCooldownTicks", 12000, 1200, 48000);
        return spec;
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

    static void onLoad(CommentedConfig config) {
        SPEC.correct(config);
        COMMENTS.forEach(config::setComment);
        collectionDistance = config.<Number>get(VILLAGER + "collectionDistance").doubleValue();
        defaultSquadius = config.getInt(GENERAL + "defaultSquadius");
        interactionDistance = config.<Number>get(VILLAGER + "interactionDistance").doubleValue();
        milkCooldownTicks = config.getInt(VILLAGER + "milkCooldownTicks");
        minVillageDistance = config.getInt(GENERAL + "minVillageDistance");
        productionStockRefreshInterval = config.getInt(GENERAL + "productionStockRefreshInterval");
        pluckCooldownTicks = config.getInt(VILLAGER + "pluckCooldownTicks");
        scanRadius = config.<Number>get(VILLAGER + "scanRadius").doubleValue();
        villagerEventLogCapacity = config.getInt(VILLAGER + "villagerEventLogCapacity");
        inventoryScale = config.getInt(VILLAGER + "inventoryScale");
        toolReplacementPercent = config.getInt(VILLAGER + "toolReplacementPercent");
        recipeCapacityMultiplier = config.getInt(VILLAGER + "recipeCapacityMultiplier");
        uniqueMultiplier = config.getInt(VILLAGER + "uniqueMultiplier");
        intellectMultiplier = config.<Number>get(VILLAGER + "intellectMultiplier").doubleValue();
        baseItemHandlingDuration = config.getInt(VILLAGER + "baseItemHandlingDuration");
        intellectSpeedRate = config.getInt(VILLAGER + "intellectSpeedRate");
        simpleTaskDifficulty = config.getInt(VILLAGER + "simpleTaskDifficulty");
        treeDifficultyMultiplier = config.getInt(VILLAGER + "treeDifficultyMultiplier");
        baseActionDuration = config.getInt(VILLAGER + "baseActionDuration");
        physiqueSpeedRate = config.getInt(VILLAGER + "physiqueSpeedRate");
        baseBreakInterval = config.getInt(VILLAGER + "baseBreakInterval");
        breakBaseMultiplier = config.<Number>get(VILLAGER + "breakBaseMultiplier").doubleValue();
        breakScalingFactor = config.<Number>get(VILLAGER + "breakScalingFactor").doubleValue();
        breakDuration = config.getInt(VILLAGER + "breakDuration");
        physiqueGainWeight = config.<Number>get(VILLAGER + "physiqueGainWeight").doubleValue();
        intellectGainWeight = config.<Number>get(VILLAGER + "intellectGainWeight").doubleValue();
        enduranceGainWeight = config.<Number>get(VILLAGER + "enduranceGainWeight").doubleValue();
        statGainDifficulty = config.getInt(VILLAGER + "statGainDifficulty");
        loadEnduranceExhaustion(config);
    }

    private static void loadEnduranceExhaustion(CommentedConfig config) {
        Object multiplier = config.get(VILLAGER + "enduranceExhaustionMultiplier");
        Object rate = config.get(VILLAGER + "enduranceReductionRate");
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
