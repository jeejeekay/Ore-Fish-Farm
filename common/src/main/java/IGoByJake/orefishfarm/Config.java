package IGoByJake.orefishfarm;

import IGoByJake.orefishfarm.platform.config.ConfigSpec;

/**
 * Settings on top of the per-fish numbers in the datapack files. Comments here are what players see: say what each
 * lever does and which way, not the formula behind it (formulas live in the code that uses them).
 */
public final class Config {
    public static final ConfigSpec SPEC;
    public static final ConfigSpec.IntValue GROWTH_TICKS, TIMER_JITTER;
    public static final ConfigSpec.ConfigValue<java.util.List<? extends String>> GROWTH_OVERRIDES;
    public static final ConfigSpec.DoubleValue SAME_SPECIES_CHANCE, CROSS_CHANCE, HYBRID_CHANCE, BREED_TIME;
    public static final ConfigSpec.DoubleValue POWER;
    public static final ConfigSpec.DoubleValue FOOD_TIME;
    public static final ConfigSpec.IntValue DEFAULT_BREED_TIME;
    public static final ConfigSpec.IntValue DEFAULT_FOOD_TICKS;
    public static final ConfigSpec.IntValue ENERGY_CAPACITY;
    public static final ConfigSpec.IntValue ENERGY_OUTPUT;
    public static final ConfigSpec.IntValue MAX_AQUARIUM_SIZE;
    public static final ConfigSpec.IntValue HABITAT_GRACE;
    public static final ConfigSpec.IntValue HABITAT_HURT;
    public static final ConfigSpec.ConfigValue<java.util.List<? extends Double>> STAT_MULTIPLIERS;
    public static final ConfigSpec.ConfigValue<java.util.List<? extends Double>> WILD_LEVEL_WEIGHTS;
    public static final ConfigSpec.DoubleValue WILD_POTENTIAL_BASE;
    public static final ConfigSpec.DoubleValue WILD_POTENTIAL_PER_LEVEL;
    public static final ConfigSpec.DoubleValue WILD_POTENTIAL_SPREAD;
    public static final ConfigSpec.DoubleValue MINUTES_PER_LEVEL;
    public static final ConfigSpec.IntValue BREED_EXTRA_ROLLS;
    public static final ConfigSpec.DoubleValue BREED_ROLL_CHANCE;
    public static final ConfigSpec.DoubleValue BREED_ROLL_CHANCE_PER_LEVEL;
    public static final ConfigSpec.DoubleValue BREED_ROLL_CHANCE_MAX;
    public static final ConfigSpec.IntValue BREED_POTENTIAL_BONUS_ROLLS;
    public static final ConfigSpec.DoubleValue TANK_SIZE_POWER;
    public static final ConfigSpec.DoubleValue TANK_REFERENCE_SIZE;
    public static final ConfigSpec.DoubleValue TANK_MAX_JOINED;
    public static final ConfigSpec.DoubleValue TANK_MAX_LONE;
    public static final ConfigSpec.DoubleValue TANK_MIN;
    public static final ConfigSpec.ConfigValue<java.util.List<? extends String>> TANK_SIZE_OVERRIDES;
    public static final ConfigSpec.ConfigValue<Boolean> CATCH_ALIVE, PLANET_LIQUIDS;
    public static final ConfigSpec.IntValue STRANDED_SECONDS;
    public static final ConfigSpec.DoubleValue HAUL_BASE, PIPE_SWIM_SPEED, CARGO_NUDGE;
    public static final ConfigSpec.IntValue PIPE_LEAVE_GAP, PIPE_SCAN_TICKS, PIPE_IDLE_SCAN_TICKS, PIPES_PER_FISH_SLOT, INVENTORIES_PER_FISH_SLOT, PIPE_MAX_FISH, PIPE_MAX_NETWORK, PIPE_MAX_COMMANDS;

    static final java.util.List<Double> DEFAULT_MULTIPLIERS = java.util.List.of(0.25, 0.5, 0.75, 1.0, 1.25, 1.5, 1.75, 2.0, 2.25, 2.5, 3.0);
    static final java.util.List<Double> DEFAULT_WEIGHTS = java.util.List.of(81.0, 243.0, 729.0, 2187.0, 729.0, 243.0, 81.0, 27.0, 9.0, 3.0, 1.0);

    static {
        ConfigSpec.Builder b = new ConfigSpec.Builder();
        b.comment("Each fish's own numbers (what it drops, power, breeding time) are in data/<namespace>/orefishfarm_fish/*.json.",
                "These settings change them for every fish. 20 ticks = 1 second.");
        b.push("growth");
        GROWTH_TICKS = b.comment("How often a fish in a Fish Tank drops its product while it eats. 400 = every 20 seconds. Higher = slower.")
                .defineInRange("growthTicks", 400, 1, 1728000);
        GROWTH_OVERRIDES = b.comment("A different timer for certain fish: \"<fish item id>=<ticks>\".",
                "The cod is here as an example (it drops nothing yet).")
                .defineList("growthTicksPerFish", java.util.List.of("minecraft:cod=4000"), o -> o instanceof String str && str.contains("="));
        TIMER_JITTER = b.comment("Timers run up to this many ticks early or late at random, so fish don't all drop at once. 0 = exact.")
                .defineInRange("timerJitterTicks", 50, 0, 72000);
        b.pop().push("breeding");
        SAME_SPECIES_CHANCE = b.comment("Chance a baby of two fish of the same species is born.").defineInRange("sameSpeciesChance", 0.5, 0.0, 1.0);
        CROSS_CHANCE = b.comment("Chance a baby of two different species is born.").defineInRange("crossChance", 0.3, 0.0, 1.0);
        HYBRID_CHANCE = b.comment("Chance a hybrid (a breeding recipe's fish) is born, unless the recipe sets its own.").defineInRange("hybridChance", 0.1, 0.0, 1.0);
        BREED_TIME = b.comment("Multiplies every fish's breeding time. 2 = fish breed half as often.").defineInRange("breedTimeMultiplier", 1.0, 0.01, 100.0);
        DEFAULT_BREED_TIME = b.comment("Breeding time in seconds for fish that don't set their own (e.g. cod).").defineInRange("defaultBreedTime", 180, 1, 86400);
        b.pop().push("food");
        FOOD_TIME = b.comment("Multiplies how long each piece of food lasts. 2 = food lasts twice as long.").defineInRange("foodTimeMultiplier", 1.0, 0.01, 100.0);
        DEFAULT_FOOD_TICKS = b.comment("How long one piece lasts, for fish foods that don't set their own.").defineInRange("defaultFoodTicks", 4800, 1, 72000);
        b.pop().push("power");
        POWER = b.comment("Multiplies the FE power fish make.").defineInRange("powerMultiplier", 1.0, 0.0, 100.0);
        ENERGY_CAPACITY = b.comment("FE each power tank block can store.").defineInRange("energyCapacity", 20000, 100, Integer.MAX_VALUE);
        ENERGY_OUTPUT = b.comment("Most FE per tick a power tank sends out.").defineInRange("energyOutput", 1000, 1, Integer.MAX_VALUE);
        b.pop().push("aquarium");
        MAX_AQUARIUM_SIZE = b.comment("Largest aquarium tanks can join into, in blocks along each side.").defineInRange("maxAquariumSize", 8, 1, 16);
        b.pop().push("habitat");
        HABITAT_GRACE = b.comment("How long a fish in the wrong habitat waits for its habitat food before it starts getting hurt.").defineInRange("graceTicks", 200, 0, 72000);
        HABITAT_HURT = b.comment("How long it is hurt before it dies. Take it out in time to save it.").defineInRange("hurtTicks", 60, 1, 72000);
        b.pop().push("stats");
        STAT_MULTIPLIERS = b.comment("What each stat level does, levels 0 to 10 (11 numbers). 1.0 = normal; 2.0 = twice the drops,",
                "food time, FE, heat or haul. Default: level 3 is normal, each level +25%, level 10 = 3x.")
                .defineList("statMultipliers", DEFAULT_MULTIPLIERS, o -> o instanceof Number);
        WILD_LEVEL_WEIGHTS = b.comment("How common each level is on wild fish, levels 0 to 10 (11 numbers; bigger = more common).",
                "Default: level 3 is half of all wild fish, level 10 is about 1 in 4,300.")
                .defineList("wildLevelWeights", DEFAULT_WEIGHTS, o -> o instanceof Number);
        WILD_POTENTIAL_BASE = b.comment("Potential is the highest level a fish's babies can reach. Higher = wild fish start with more potential.")
                .defineInRange("wildPotentialBase", 9.0, -10.0, 20.0);
        WILD_POTENTIAL_PER_LEVEL = b.comment("How much less potential a wild fish has for each level it already has.").defineInRange("wildPotentialPerLevel", 0.5, -5.0, 5.0);
        WILD_POTENTIAL_SPREAD = b.comment("How much wild potential varies at random.").defineInRange("wildPotentialSpread", 1.5, 0.0, 10.0);
        MINUTES_PER_LEVEL = b.comment("Minutes a fish lives in a tank or pipe to gain 1 level in one of its stats, until all reach their potential.",
                "Fish that eat only grow while they are fed. 0 = fish never grow.").defineInRange("minutesPerLevel", 30.0, 0.0, 100000.0);
        BREED_EXTRA_ROLLS = b.comment("Babies' stats. Higher = babies more likely to beat their parents.").defineInRange("breedBonusRolls", 1, 0, 40);
        BREED_ROLL_CHANCE = b.comment("Higher = babies' stats come out higher.").defineInRange("breedRollBaseChance", 0.25, 0.0, 1.0);
        BREED_ROLL_CHANCE_PER_LEVEL = b.comment("Higher = strong parents help more.").defineInRange("breedRollChancePerPoint", 0.025, -1.0, 1.0);
        BREED_ROLL_CHANCE_MAX = b.comment("Cap on how much strong parents help.").defineInRange("breedRollChanceMax", 0.5, 0.0, 1.0);
        BREED_POTENTIAL_BONUS_ROLLS = b.comment("Babies' potential. Higher = babies more likely to gain potential.")
                .defineInRange("breedPotentialBonusRolls", -1, -40, 40);
        b.pop().push("tank_display");
        TANK_SIZE_POWER = b.comment("How much a mob's real size shows in tanks. 0 = all the same size, 1 = true to size.")
                .defineInRange("sizePower", 0.5, 0.0, 1.0);
        TANK_REFERENCE_SIZE = b.comment("A mob this long (in blocks) is drawn at the normal size.").defineInRange("referenceSize", 0.5, 0.05, 8.0);
        TANK_MAX_JOINED = b.comment("Largest a fish is drawn, in blocks: in an aquarium of 2+ tanks, and in a single tank.")
                .defineInRange("maxSizeJoined", 0.8, 0.1, 2.0);
        TANK_MAX_LONE = b.defineInRange("maxSizeLone", 0.6, 0.1, 1.0);
        TANK_MIN = b.comment("Smallest a fish is drawn, in blocks (babies can be smaller).").defineInRange("minSize", 0.2, 0.02, 1.0);
        TANK_SIZE_OVERRIDES = b.comment("Fix a mob that looks too big or too small in tanks and pipes: \"<entity id>=<multiplier>\"",
                "(below 1 = smaller). Ore Fish Farm's own fish need nothing here.")
                .defineList("modelSizeFixes", java.util.List.of(
                        "minecraft:cod=0.53", "minecraft:salmon=0.45", "minecraft:tropical_fish=0.62",
                        "minecraft:pufferfish=0.6", "minecraft:axolotl=0.44", "minecraft:tadpole=0.64"),
                        o -> o instanceof String str && str.contains("="));
        b.pop().push("fishing");
        CATCH_ALIVE = b.comment("Ore fish are caught alive. With a matching bucket in your inventory one comes up straight in a Fish Bucket;",
                "without one it is a live fish item with its stats, that a matching bucket picks up later (click the bucket onto it).",
                "false = fish without a bucket come up as plain fish items with no stats.").define("catchAlive", true);
        STRANDED_SECONDS = b.comment("Seconds of air a fish has when its tank or pipe is broken and it flops out. Scoop it up with its habitat's bucket in time.")
                .defineInRange("strandedSeconds", 120, 15, 1600);
        PLANET_LIQUIDS = b.comment("Ad Astra: true = the Desh Snapper, Oarstrum and Calorcanth also bite in water and lava on the Moon, Mars and Venus.",
                "false = only in the space around them (void fishing). Needs a restart or /reload.").define("planetLiquids", true);
        b.pop().push("pipes");
        HAUL_BASE = b.comment("Items a normal hauling fish carries per trip (its Haul stat multiplies this).").defineInRange("haulBase", 4.0, 0.01, 1000.0);
        PIPE_SWIM_SPEED = b.comment("How fast hauling fish swim, in blocks per second.").defineInRange("swimSpeed", 4.0, 0.25, 64.0);
        CARGO_NUDGE = b.comment("Where a pipe fish holds its cargo: negative = closer to the fish. Can be changed while the game runs.")
                .defineInRange("cargoNudge", -0.06, -0.5, 0.5);
        PIPE_LEAVE_GAP = b.comment("Ticks between two hauling fish leaving the same spot, so they don't swim on top of each other (20 = a second).",
                "A fish with nobody just ahead of it leaves at once.").defineInRange("leaveGap", 10, 0, 400);
        PIPE_SCAN_TICKS = b.comment("How often a network looks for work. Lower = quicker to react, more work for the server.").defineInRange("scanTicks", 20, 1, 1200);
        PIPE_IDLE_SCAN_TICKS = b.comment("An idle network slows its looking down to this.").defineInRange("idleScanTicks", 40, 1, 2400);
        PIPES_PER_FISH_SLOT = b.comment("A network gets one more fish slot for every this many pipes...").defineInRange("pipesPerExtraFishSlot", 4, 1, 4096);
        INVENTORIES_PER_FISH_SLOT = b.comment("...and this many connected inventories (it needs both).").defineInRange("inventoriesPerExtraFishSlot", 2, 1, 4096);
        PIPE_MAX_FISH = b.comment("Most fish slots a network can have.").defineInRange("maxFishSlots", 16, 1, 16);
        PIPE_MAX_NETWORK = b.comment("Most pipes in one network; more pipes make a separate network.").defineInRange("maxPipesPerNetwork", 2048, 1, 65536);
        PIPE_MAX_COMMANDS = b.comment("Most commands in one network.").defineInRange("maxCommands", 64, 1, 256);
        b.pop();
        SPEC = b.build();
    }

    private Config() {}

    /** Reads config/orefishfarm-common.toml (the file Forge used to write; same name and layout on every loader). */
    static void load() {
        SPEC.load(IGoByJake.orefishfarm.platform.Platform.get().configDir().resolve("orefishfarm-common.toml"));
    }

    private static java.util.Map<String, Float> overrides;
    private static java.util.List<? extends String> overridesFrom;

    /**
     * The modelSizeFixes multiplier for this entity id (1 if none). Tanks and pipes size a mob by its hitbox's longest
     * side; a fix corrects models longer or shorter than their hitbox: multiplier = hitbox longest side / model longest
     * side (model = its boxes' extent along the body or top to bottom, in pixels / 16). Vanilla 1.20.1: cod 0.5 / 0.94
     * = 0.53; salmon 0.7 / 1.56 = 0.45; tropical 0.5 / 0.81 = 0.62; puffer (shown puffed) 0.7 / 0.63 = 1.1, set to 0.6 by
     * eye (round fish look bigger); axolotl 0.75 / 1.69 = 0.44; tadpole 0.4 / 0.63 = 0.64.
     */
    public static float tankSizeOverride(String entityId) {
        java.util.List<? extends String> list = TANK_SIZE_OVERRIDES.get();
        if (list != overridesFrom) {
            java.util.Map<String, Float> m = new java.util.HashMap<>();
            for (String line : list) {
                int i = line.indexOf('=');
                try {
                    m.put(line.substring(0, i).trim(), Float.parseFloat(line.substring(i + 1).trim()));
                } catch (Exception ignored) {
                }
            }
            overrides = m;
            overridesFrom = list;
        }
        return overrides.getOrDefault(entityId, 1F);
    }

    private static java.util.Map<String, Integer> growth;
    private static java.util.List<? extends String> growthFrom;

    /** Ticks between this fish's drops: its growthTicksPerFish entry, else growthTicks. */
    public static int growthTicks(net.minecraft.world.item.Item item) {
        try {
            java.util.List<? extends String> list = GROWTH_OVERRIDES.get();
            if (list != growthFrom) {
                java.util.Map<String, Integer> m = new java.util.HashMap<>();
                for (String line : list) {
                    int i = line.indexOf('=');
                    try {
                        m.put(line.substring(0, i).trim(), Math.max(1, Integer.parseInt(line.substring(i + 1).trim())));
                    } catch (Exception ignored) {
                    }
                }
                growth = m;
                growthFrom = list;
            }
            Integer t = item == null ? null : growth.get(String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item)));
            return t != null ? t : GROWTH_TICKS.get();
        } catch (IllegalStateException e) {
            return 400; // config not loaded yet
        }
    }

    /** The multiplier for a stat level (from statMultipliers; the default list if that isn't 11 numbers). */
    public static double statMultiplier(int level) {
        java.util.List<? extends Double> l = listOr(STAT_MULTIPLIERS, DEFAULT_MULTIPLIERS);
        return l.get(Math.max(0, Math.min(10, level))).doubleValue();
    }

    @SuppressWarnings("unchecked")
    public static java.util.List<Double> wildLevelWeights() {
        return (java.util.List<Double>) listOr(WILD_LEVEL_WEIGHTS, DEFAULT_WEIGHTS);
    }

    private static java.util.List<? extends Double> listOr(ConfigSpec.ConfigValue<java.util.List<? extends Double>> v, java.util.List<Double> fallback) {
        try {
            java.util.List<? extends Number> raw = v.get();
            if (raw == null || raw.size() != 11) return fallback;
            java.util.List<Double> out = new java.util.ArrayList<>(11);
            for (Number n : raw) out.add(n.doubleValue());
            return out;
        } catch (IllegalStateException | ClassCastException e) {
            return fallback; // config not loaded yet (e.g. a tooltip on the title screen), or a bad entry
        }
    }
}
