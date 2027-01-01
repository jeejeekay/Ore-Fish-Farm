package IGoByJake.orefishfarm.data;

import IGoByJake.orefishfarm.Config;
import IGoByJake.orefishfarm.OreFishFarm;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything about which items are fish, what they make and what they breed into is datapack data:
 *
 * <pre>
 * data/&lt;ns&gt;/orefishfarm_fish/&lt;name&gt;.json
 *   { "fish": "orefishfarm:ironpaima",
 *     "product": { "item": "orefishfarm:iron_scale", "count": 1 },   (optional: a fish can make nothing)
 *     "products": [ { "item": "orefishfarm:brass_scale", "count": 1, "weight": 6 },     optional: a weighted list;
 *                   { "item": "...", "weight": 2, "food": "orefishfarm:brine_flakes" },   only while the aquarium eats
 *                   { "item": "...", "weight": 2, "traits": ["orefishfarm:charged"] } ],  this (item or "#tag"), only
 *                                                 if the fish carries these genes. None met = the plain "product".
 *     "wild_genes": { "chance": 0.6, "one_of": ["orefishfarm:oak", "orefishfarm:birch"], "liquid": "lava" },
 *                               optional: a wild fish (caught or scooped) gets one of these genes at random, this often.
 *                               With "liquid" (water, lava or void): only a fish caught alive in that liquid does (an
 *                               Obsidmarlin is Hot Blooded only when it comes out of lava, see obsidmarlin.json).
 *                               Pair it with "products" entries that need those genes (see barkacuda.json).
 *     "product_tag": "orefishfarm:bark_scales",   optional: shed a random item of this tag instead (product = the count
 *                                                 and what shows when the tag is empty; may be left out)
 *                               A fish in a Fish Tank drops its product every growth timer while it eats (config
 *                               [growth]: 20 seconds unless set for that fish), times its Yield stat.
 *     "breed_time": 180,        seconds of eating between this fish's breeding tries (optional; config default 180).
 *                               0 = never breeds, except where a breeding recipe names it.
 *     "power": 30,              FE/tick while eating in a power tank (optional; 0 = not a power fish)
 *     "heat": 0.6,              how much this fish warms its aquarium while it eats (optional; 0 = not a heat fish).
 *                               The aquarium adds up its eating heat fish (each times its Heat stat factor) per block:
 *                               0.25 = smouldering, 0.7 = kindled, 1.4 = seething (read by Create as burner heat).
 *     "slow": 10,                      drops, breeding and growing up take this many times longer (optional)
 *     "habitat": "orefishfarm:water",  which tank it lives in (optional; water by default). A list names every habitat
 *                               it can live in, its own first: ["orefishfarm:water", "orefishfarm:heated"]. Any of their
 *                               buckets then catches, scoops and carries it, and a fish with a lava habitat swims in
 *                               lava and does not burn (see obsidmarlin.json).
 *     "bucket": "somemod:fish_bucket", optional: this mod's own bucket for the fish (else the generic Fish Bucket)
 *     "haul": 1.0,              optional: hauling fish (#orefishfarm:hauling_fish) carry this many times more in Pipe Tanks
 *     "scale": 2.0,               optional: the living mob (model and hitbox) is this many times bigger; tanks and screens unchanged
 *     "shear": { "item": "minecraft:string", "min": 1, "max": 3, "regrow": 6000 } }
 *                               optional: the living fish can be sheared like a sheep (only fish without a mob of
 *                               their own, i.e. drawn by Ore Fish Farm's data fish). Drops min..max of the item, then
 *                               shows {@code models/fish/<fish>_sheared.json} (and {@code _sheared_tail}, if there is one)
 *                               until the coat grows back after "regrow" ticks.
 *
 * data/&lt;ns&gt;/orefishfarm_breeding/&lt;name&gt;.json
 *   { "parents": ["orefishfarm:cuprum_eel", "orefishfarm:sturgzinc"],
 *     "traits": ["orefishfarm:hot_blooded"],   optional: genes (traits) the baby must inherit
 *     "result": "orefishfarm:sea_brass",
 *     "chance": 0.1 }   optional: chance the result is born on a try (default: the config's hybridChance)
 *   A recipe: any baby of these two that inherited all the traits becomes the result (with no traits, every baby
 *   does). The two are then a valid pair whatever their breeding groups. Where several recipes fit, the one with
 *   the most traits wins. How often fish try is each fish's breed_time (see TankBlockEntity.breed).
 *   (Older files: genes on a parent and "requires" are read as traits too.)
 *
 * data/&lt;ns&gt;/tags/item/breeding/&lt;group&gt;.json   breeding groups (hidden from players; recipes are what JEI shows)
 *   Two fish of different species can breed when they share a breeding group tag (any namespace); the baby is one
 *   of the two species at random, 3 levels lower. Two of the same species can always breed (breed_chance above 0).
 *
 * data/&lt;ns&gt;/orefishfarm_gene/&lt;gene&gt;.json   (optional; the gene itself is a genes/ item tag, see FishGenes)
 *   { "color": "#C040C0" }
 *
 * data/&lt;ns&gt;/orefishfarm_food/&lt;name&gt;.json
 *   { "item": "orefishfarm:fish_food", "ticks": 4800,   how long one piece feeds one fish
 *     "habitat": "orefishfarm:void" }   optional: while it is being eaten, any fish survives in a tank of this habitat
 *
 * data/&lt;ns&gt;/orefishfarm_habitat/&lt;name&gt;.json   (the file name is the habitat id)
 *   { "look": "water" | "lava" | "void",   how the tank is drawn
 *     "color": "#3F9FE4",                  tint of the fill (water look only)
 *     "kit": "minecraft:lava_bucket",     item that turns a Fish Tank into this habitat (its bucket)
 *     "bucket": "minecraft:lava_bucket",   filled container that carries this habitat's fish
 *     "empty": "minecraft:bucket" }        what is left when such a fish is let out
 * </pre>
 *
 * Any item can be made a fish this way. Items in {@code #orefishfarm:tank_fish} without a file are fish that
 * make nothing but can breed; items in {@code #orefishfarm:fish_food} without a file last {@code defaultFoodTicks}.
 * Files naming an item that isn't installed are skipped, so packs can ship entries for optional mods.
 */
public final class FishData {
    private static final Logger LOG = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().create();

    public static final TagKey<Item> TANK_FISH = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, ResourceLocation.fromNamespaceAndPath(OreFishFarm.MODID, "tank_fish"));
    public static final TagKey<Item> FISH_FOOD = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, ResourceLocation.fromNamespaceAndPath(OreFishFarm.MODID, "fish_food"));
    /** Fish that live in Pipe Tanks and carry items (species items, e.g. minecraft:cod). */
    public static final TagKey<Item> HAULING_FISH = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, ResourceLocation.fromNamespaceAndPath(OreFishFarm.MODID, "hauling_fish"));

    /** Fish file "haul": this species' multiplier on what it carries (default 1). Read where the files are (server). */
    private static Map<Item, Float> hauls = Map.of();

    public static boolean isHauler(@Nullable Fish f) {
        return f != null && new ItemStack(f.item()).is(HAULING_FISH);
    }

    /** A live fish (in its bucket) that can go in Pipe Tanks. */
    public static boolean isHaulingFish(ItemStack stack) {
        return isFish(stack) && isHauler(fish(stack));
    }

    public static float haulMultiplier(Fish f) {
        return hauls.getOrDefault(f.item(), 1F);
    }

    /** Every fish lives here unless its file says otherwise. */
    public static final ResourceLocation WATER = ResourceLocation.fromNamespaceAndPath(OreFishFarm.MODID, "water");
    /** Alex's Caves' acid (only with that mod). */
    public static final ResourceLocation ACID = ResourceLocation.fromNamespaceAndPath(OreFishFarm.MODID, "acid");

    /**
     * bucket: the filled container that carries a fish of this habitat (water bucket, lava bucket, or a plain
     * bucket for void fish); it also scoops a newborn out of a tank. empty: what is left when such a fish is let out;
     * crafting a fish bucket into something gives it back.
     */
    public record Habitat(ResourceLocation id, String look, int color, @Nullable Item kit, Item bucket, Item empty) {}

    public record Food(int ticks, @Nullable ResourceLocation habitat) {}

    private static final Habitat DEFAULT_WATER = new Habitat(WATER, "water", 0x3F9FE4, null, net.minecraft.world.item.Items.WATER_BUCKET, net.minecraft.world.item.Items.BUCKET);

    /** bucket: another mod's own bucket for this fish, if it has one (else the generic Fish Bucket is used). */
    /** How big each species is drawn (fish file "scale", default 1); synced to clients. */
    private static Map<Item, Float> scales = Map.of();
    /** Fish that shed a random item from a tag each time ("product_tag"), e.g. the Barkacuda's bark scales. */
    private static Map<Item, ResourceLocation> productTags = Map.of();
    private static Map<Item, ResourceLocation> pendingProductTags = Map.of();

    /**
     * One entry of a fish's "products" list: the item, its weight against the other entries, and what it needs: a
     * food the aquarium is eating (an item id, or "#tag") and genes the fish carries.
     */
    public record Drop(ItemStack item, int weight, @Nullable String food, List<ResourceLocation> traits) {
        public boolean fedBy(ItemStack eating) {
            if (food == null) return true;
            if (eating == null || eating.isEmpty()) return false;
            if (food.startsWith("#")) return eating.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, ResourceLocation.parse(food.substring(1))));
            return String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(eating.getItem())).equals(food);
        }
    }

    /**
     * A wild fish's chance of one random gene from a list ("wild_genes"); with a liquid, only for a fish caught alive
     * in that liquid. Server side only.
     */
    public record WildGenes(float chance, List<ResourceLocation> oneOf, @Nullable String liquid) {}
    private static Map<Item, WildGenes> wildGenes = Map.of();

    @Nullable
    public static WildGenes wildGenes(Item fish) {
        return wildGenes.get(fish);
    }

    private static Map<Item, List<Drop>> drops = Map.of();
    private static Map<Item, List<Drop>> pendingDrops = Map.of();

    /** The habitats a species can live in besides its own (a list in its file's "habitat"); synced to clients. */
    private static Map<Item, List<ResourceLocation>> moreHabitats = Map.of();
    private static Map<Item, List<ResourceLocation>> pendingMoreHabitats = Map.of();

    /** Every habitat this species can live in: its own first, then any others its file lists. */
    public static List<ResourceLocation> habitats(Fish f) {
        List<ResourceLocation> more = moreHabitats.get(f.item());
        if (more == null || more.isEmpty()) return List.of(f.habitat());
        List<ResourceLocation> out = new ArrayList<>();
        out.add(f.habitat());
        for (ResourceLocation h : more) if (!out.contains(h)) out.add(h);
        return out;
    }

    /** Whether this fish can live in a tank (or bucket) of this habitat. */
    public static boolean livesIn(ItemStack fish, ResourceLocation habitat) {
        Fish f = fish(fish);
        return f == null ? WATER.equals(habitat) : habitats(f).contains(habitatId(habitat));
    }

    /**
     * The habitat whose bucket this live fish is in: the one saved on a Fish Bucket when its species can live there
     * (an Obsidmarlin in a lava bucket), else the species' own.
     */
    public static ResourceLocation bucketHabitat(ItemStack stack) {
        Fish f = fish(stack);
        if (f == null) return WATER;
        ResourceLocation saved = IGoByJake.orefishfarm.FishBucketItem.habitat(stack);
        if (saved != null) saved = habitatId(saved);
        return saved != null && habitats(f).contains(saved) ? saved : f.habitat();
    }

    /** The habitat of this fish that the container is the bucket of (so it can scoop or catch the fish), or null. */
    @Nullable
    public static ResourceLocation scoopHabitat(ItemStack fish, ItemStack container) {
        if (container.isEmpty()) return null;
        Fish f = fish(fish);
        if (f == null) return null;
        for (ResourceLocation h : habitats(f)) if (container.is(habitat(h).bucket())) return h;
        return null;
    }

    /** A void fish: one of its habitats looks like the void. It lives in void tanks and the Void Bucket only. */
    public static boolean voidFish(Item species) {
        Fish f = byItem(species);
        if (f == null) return false;
        for (ResourceLocation h : habitats(f)) if ("void".equals(habitat(h).look())) return true;
        return false;
    }

    /** A lava fish: one of its habitats looks like lava. Its mob swims in lava as in water and does not burn. */
    public static boolean lavaFish(Item species) {
        Fish f = byItem(species);
        if (f == null) return false;
        for (ResourceLocation h : habitats(f)) if ("lava".equals(habitat(h).look())) return true;
        return false;
    }

    /** An acid fish (Alex's Caves): lives in acid as in water. */
    public static boolean acidFish(Item species) {
        Fish f = byItem(species);
        return f != null && habitats(f).contains(ACID);
    }

    /** A fish that crawls along the floor and walls instead of swimming (snails). */
    public static boolean crawls(ItemStack fish) {
        return fish.is(CRAWLERS);
    }

    public static final net.minecraft.tags.TagKey<Item> CRAWLERS = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, ResourceLocation.fromNamespaceAndPath(OreFishFarm.MODID, "crawlers"));

    /** How many times longer than usual this species takes to drop, breed and grow ("slow" in its file; 1 = normal). Its appetite is not slowed. */
    public static float slow(Item species) {
        return slows.getOrDefault(species, 1F);
    }

    private static Map<Item, Float> slows = Map.of();

    /** This fish's "products" list, or empty if it has none. */
    public static List<Drop> drops(Fish f) {
        return drops.getOrDefault(f.item(), List.of());
    }

    /**
     * What this fish sheds this time. With a "products" list: a weighted pick among the entries whose food and genes
     * are met (none met = its plain product). Otherwise a random item of its product tag, or its product.
     */
    public static ItemStack productFor(Fish f, net.minecraft.util.RandomSource random, ItemStack fish, ItemStack eating) {
        List<Drop> list = drops(f);
        if (list.isEmpty()) return productFor(f, random);
        List<Drop> ok = new ArrayList<>();
        int total = 0;
        for (Drop d : list) {
            if (d.weight() > 0 && d.fedBy(eating) && FishGenes.hasAll(fish, d.traits())) { ok.add(d); total += d.weight(); }
        }
        if (ok.isEmpty()) return productFor(f, random); // nothing met: its product tag at random, or its product
        int roll = random.nextInt(total);
        for (Drop d : ok) {
            roll -= d.weight();
            if (roll < 0) return d.item().copy();
        }
        return f.product().copy();
    }

    /** What this fish sheds this time: a random item from its product tag, or its product. */
    public static ItemStack productFor(Fish f, net.minecraft.util.RandomSource random) {
        List<ItemStack> all = productChoices(f);
        return all.isEmpty() ? f.product().copy() : all.get(random.nextInt(all.size())).copy();
    }

    /** Every item this fish can shed (the tag's items, or just its product). */
    public static List<ItemStack> productChoices(Fish f) {
        ResourceLocation tag = productTags.get(f.item());
        if (tag == null) return List.of(f.product().copy());
        List<ItemStack> out = new ArrayList<>();
        net.minecraft.core.registries.BuiltInRegistries.ITEM.getTagOrEmpty(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, tag))
                .forEach(h -> out.add(new ItemStack(h.value(), Math.max(1, f.product().getCount()))));
        return out.isEmpty() ? List.of(f.product().copy()) : out;
    }

    public static float scale(Item fish) {
        return scales.getOrDefault(fish, 1F);
    }

    /** What shearing a living fish drops, and how long its coat takes to grow back (server side only). */
    public record Shear(Item drop, int min, int max, int regrow) {}

    private static Map<Item, Shear> shears = Map.of();

    @Nullable
    public static Shear shear(ItemStack fish) {
        return fish.isEmpty() ? null : shears.get(fish.getItem());
    }

    public record Fish(Item item, ItemStack product, int growthTicks, float breedTime, int power, ResourceLocation habitat, @Nullable Item bucket, float heat) {
        /** A power fish: a "power" in its file, or in #orefishfarm:power_fish (then {@link #TAG_POWER} FE/t). */
        public boolean makesPower() { return this.power > 0 || new ItemStack(this.item).is(IGoByJake.orefishfarm.FishItem.POWER_FISH); }
        public boolean makesHeat() { return this.heat > 0; }
        /** A product of its own, or a product tag with something in it (then the product may be left out). */
        public boolean makesProduct() { return !this.product.isEmpty() || !productChoices(this).get(0).isEmpty(); }
    }

    /** FE/t for a fish that is only in #orefishfarm:power_fish, with no "power" in its file. */
    public static final int TAG_POWER = 4;

    /** Has drops: a product, a "products" list or a product tag. */
    public static boolean hasDrops(@Nullable Fish f) {
        return f != null && (f.makesProduct() || !drops(f).isEmpty());
    }

    /**
     * Needs food: a fish that makes something (drops, power or heat). Other fish don't eat; they breed on the
     * aquarium's bite clock without food.
     */
    public static boolean eats(@Nullable Fish f) {
        return f != null && (hasDrops(f) || f.makesPower() || f.makesHeat());
    }

    /**
     * A breeding recipe: a baby of these two species that inherited every one of the traits becomes the result.
     * With no traits, every baby of the pair does. The recipe also makes the two a valid breeding pair. chance: the
     * chance the result is born (below 0 = the config's hybridChance).
     */
    public record Cross(Item a, Item b, ItemStack result, List<ResourceLocation> traits, float chance) {
        boolean matches(Item x, Item y) { return (x == a && y == b) || (x == b && y == a); }
    }

    private static Map<Item, Fish> fish = Map.of();
    private static Map<Item, Fish> byBucket = Map.of();
    private static List<Cross> crosses = List.of();
    private static Map<Item, Food> foods = Map.of();
    private static Map<ResourceLocation, Habitat> habitats = Map.of();
    private static Map<ResourceLocation, Integer> geneColors = Map.of();
    /** False on a client connected to a remote server, where the files aren't known: slots then accept anything and the server decides. */
    private static boolean loaded;
    /** True where the files were read from disk (a server, or singleplayer); clients elsewhere get them over the network. */
    private static boolean fromDisk;

    private FishData() {}

    public static boolean loaded() { return loaded; }

    /** FE/tick this fish makes in a Power Tank, after the config multiplier. */
    public static int powerPerTick(Fish f) {
        int base = f.power() > 0 ? f.power() : f.makesPower() ? TAG_POWER : 0;
        return fromDisk ? (int) Math.round(base * Config.POWER.get()) : base;
    }

    /** Ticks between this fish's drops in a Fish Tank: config [growth] (synced copies carry the server's number). */
    public static int growthTicks(Fish f) {
        return fromDisk || f.growthTicks() <= 0 ? Math.round(Config.growthTicks(f.item()) * slow(f.item())) : f.growthTicks();
    }

    /** Ticks of eating between this fish's breeding tries (0 = it never tries). */
    public static int breedTicks(Fish f) {
        return f.breedTime() <= 0 ? 0 : Math.max(1, (int) Math.round(f.breedTime() * 20 * Config.BREED_TIME.get()));
    }

    public static boolean canBreed(Fish f) { return f.breedTime() > 0; }

    /** The chance a baby is born, by what it is: one species (both parents and baby), a mix of two, or a recipe fish. */
    public static float sameSpeciesChance() { return Config.SAME_SPECIES_CHANCE.get().floatValue(); }
    public static float crossChance() { return Config.CROSS_CHANCE.get().floatValue(); }
    public static float hybridChance(Cross c) { return c.chance() >= 0 ? c.chance() : Config.HYBRID_CHANCE.get().floatValue(); }

    /**
     * Whether these two fish can breed with each other: a breeding recipe names them, or they're the same species, or
     * they share a breeding group tag (#*:breeding/*). Without a recipe, a fish with breed_time 0 can't breed at all.
     */
    public static boolean canPair(Fish fx, Fish fy) {
        if (cross(fx.item(), fy.item()) != null) return true;
        if (!canBreed(fx) || !canBreed(fy)) return false;
        if (fx.item() == fy.item()) return true;
        java.util.Set<ResourceLocation> gx = breedingGroups(fx.item());
        for (ResourceLocation g : breedingGroups(fy.item())) if (gx.contains(g)) return true;
        return false;
    }

    /** The breeding group tags (any namespace, path breeding/...) this fish is in. */
    public static java.util.Set<ResourceLocation> breedingGroups(Item item) {
        java.util.Set<ResourceLocation> out = new java.util.HashSet<>();
        net.minecraft.core.registries.BuiltInRegistries.ITEM.wrapAsHolder(item).tags().forEach(t -> {
            if (t.location().getPath().startsWith("breeding/")) out.add(t.location());
        });
        return out;
    }

    /** The hybrid rules for these two species (either way round). */
    public static List<Cross> hybridsFor(Item x, Item y) {
        List<Cross> out = new ArrayList<>();
        for (Cross c : crosses) if (c.matches(x, y)) out.add(c);
        return out;
    }

    public static java.util.Collection<Fish> allFish() {
        return fish.values();
    }

    /**
     * Fish Buckets for the fish that have neither their own bucket nor their own mob (data-pack fish such as
     * Quicreate's glass eel), sorted by id, so the creative tab and JEI can list them next to the built-in ones.
     */
    public static List<ItemStack> extraBuckets() {
        java.util.Set<ResourceLocation> mobs = new java.util.HashSet<>();
        for (var m : IGoByJake.orefishfarm.Registry.FISH_MOBS) mobs.add(m.getId());
        List<ItemStack> out = new java.util.ArrayList<>();
        fish.values().stream()
                .filter(f -> f.bucket() == null)
                .map(Fish::item)
                .filter(i -> { ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i); return id != null && !mobs.contains(id); })
                .sorted(java.util.Comparator.comparing(i -> String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i))))
                .forEach(i -> out.add(IGoByJake.orefishfarm.FishBucketItem.of(i)));
        return out;
    }

    public static List<Cross> allCrosses() {
        return crosses;
    }

    /** Every item that works as fish food (files plus the tag). */
    public static List<ItemStack> allFoods() {
        java.util.LinkedHashSet<Item> out = new java.util.LinkedHashSet<>(foods.keySet());
        net.minecraft.core.registries.BuiltInRegistries.ITEM.getTagOrEmpty(FISH_FOOD).forEach(h -> out.add(h.value()));
        List<ItemStack> list = new ArrayList<>();
        out.forEach(i -> list.add(new ItemStack(i)));
        return list;
    }

    /** Sent to each player on join and /reload (see Network): fish (power already multiplied) and foods. */
    public static void write(net.minecraft.network.RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(fish.size());
        for (Fish f : fish.values()) {
            buf.writeResourceLocation(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(f.item()));
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, f.product());
            buf.writeVarInt(growthTicks(f));
            buf.writeFloat(f.breedTime());
            buf.writeVarInt(powerPerTick(f));
            buf.writeResourceLocation(f.habitat());
            buf.writeBoolean(f.bucket() != null);
            if (f.bucket() != null) buf.writeResourceLocation(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(f.bucket()));
            buf.writeFloat(f.heat());
            buf.writeFloat(scale(f.item()));
            buf.writeFloat(slow(f.item()));
            writeIds(buf, moreHabitats.getOrDefault(f.item(), List.of()));
            ResourceLocation pt = productTags.get(f.item());
            buf.writeUtf(pt == null ? "" : pt.toString());
            List<Drop> dl = drops.getOrDefault(f.item(), List.of());
            buf.writeVarInt(dl.size());
            for (Drop d : dl) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, d.item());
                buf.writeVarInt(d.weight());
                buf.writeUtf(d.food() == null ? "" : d.food());
                writeIds(buf, d.traits());
            }
        }
        buf.writeVarInt(crosses.size());
        for (Cross c : crosses) {
            buf.writeResourceLocation(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(c.a()));
            buf.writeResourceLocation(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(c.b()));
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, c.result());
            writeIds(buf, c.traits());
            buf.writeFloat(c.chance());
        }
        buf.writeVarInt(foods.size());
        foods.forEach((item, food) -> {
            buf.writeResourceLocation(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item));
            buf.writeVarInt(food.ticks());
            buf.writeBoolean(food.habitat() != null);
            if (food.habitat() != null) buf.writeResourceLocation(food.habitat());
        });
        buf.writeVarInt(habitats.size());
        for (Habitat h : habitats.values()) {
            buf.writeResourceLocation(h.id());
            buf.writeUtf(h.look());
            buf.writeInt(h.color());
            buf.writeBoolean(h.kit() != null);
            if (h.kit() != null) buf.writeResourceLocation(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(h.kit()));
            buf.writeResourceLocation(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(h.bucket()));
            buf.writeResourceLocation(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(h.empty()));
        }
        buf.writeVarInt(geneColors.size());
        geneColors.forEach((id, c) -> {
            buf.writeResourceLocation(id);
            buf.writeInt(c);
        });
    }

    private static void writeIds(net.minecraft.network.RegistryFriendlyByteBuf buf, List<ResourceLocation> ids) {
        buf.writeVarInt(ids.size());
        ids.forEach(buf::writeResourceLocation);
    }

    private static List<ResourceLocation> readIds(net.minecraft.network.RegistryFriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<ResourceLocation> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(buf.readResourceLocation());
        return out;
    }

    public record Synced(Map<Item, Fish> fish, List<Cross> crosses, Map<Item, Food> foods, Map<ResourceLocation, Habitat> habitats,
                         Map<ResourceLocation, Integer> geneColors, Map<Item, Float> scales, Map<Item, Float> slows) {}

    public static Synced read(net.minecraft.network.RegistryFriendlyByteBuf buf) {
        Map<Item, Fish> f = new HashMap<>();
        Map<Item, Float> sc = new HashMap<>();
        Map<Item, Float> sl = new HashMap<>();
        Map<Item, ResourceLocation> tagsIn = new HashMap<>();
        Map<Item, List<Drop>> dropsIn = new HashMap<>();
        Map<Item, List<ResourceLocation>> moreIn = new HashMap<>();
        int n = buf.readVarInt();
        for (int i = 0; i < n; i++) {
            Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(buf.readResourceLocation());
            ItemStack product = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
            int gt = buf.readVarInt();
            float bc = buf.readFloat();
            int pw = buf.readVarInt();
            ResourceLocation hab = buf.readResourceLocation();
            Item bucket = buf.readBoolean() ? net.minecraft.core.registries.BuiltInRegistries.ITEM.get(buf.readResourceLocation()) : null;
            float heat = buf.readFloat();
            float size = buf.readFloat();
            float slowness = buf.readFloat();
            if (item != null && slowness != 1F) sl.put(item, slowness);
            List<ResourceLocation> more = readIds(buf);
            if (item != null && !more.isEmpty()) moreIn.put(item, more);
            String pt = buf.readUtf();
            if (item != null && !pt.isEmpty()) tagsIn.put(item, ResourceLocation.parse(pt));
            int nd = buf.readVarInt();
            List<Drop> dl = new ArrayList<>();
            for (int k = 0; k < nd; k++) {
                ItemStack di = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
                int w = buf.readVarInt();
                String food = buf.readUtf();
                dl.add(new Drop(di, w, food.isEmpty() ? null : food, readIds(buf)));
            }
            if (item != null && !dl.isEmpty()) dropsIn.put(item, dl);
            Fish fish = new Fish(item, product, gt, bc, pw, hab, bucket, heat);
            if (item != null) {
                f.put(item, fish);
                if (size != 1F) sc.put(item, size);
            }
        }
        List<Cross> x = new ArrayList<>();
        n = buf.readVarInt();
        for (int i = 0; i < n; i++) {
            Item a = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(buf.readResourceLocation());
            Item b = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(buf.readResourceLocation());
            ItemStack r = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
            List<ResourceLocation> t = readIds(buf);
            float ch = buf.readFloat();
            if (a != null && b != null) x.add(new Cross(a, b, r, t, ch));
        }
        Map<Item, Food> food = new HashMap<>();
        n = buf.readVarInt();
        for (int i = 0; i < n; i++) {
            Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(buf.readResourceLocation());
            int t = buf.readVarInt();
            ResourceLocation h = buf.readBoolean() ? buf.readResourceLocation() : null;
            if (item != null) food.put(item, new Food(t, h));
        }
        Map<ResourceLocation, Habitat> hab = new HashMap<>();
        n = buf.readVarInt();
        for (int i = 0; i < n; i++) {
            ResourceLocation id = buf.readResourceLocation();
            String look = buf.readUtf();
            int color = buf.readInt();
            Item kit = buf.readBoolean() ? net.minecraft.core.registries.BuiltInRegistries.ITEM.get(buf.readResourceLocation()) : null;
            Item bucket = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(buf.readResourceLocation());
            Item empty = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(buf.readResourceLocation());
            hab.put(id, new Habitat(id, look, color, kit, bucket, empty));
        }
        Map<ResourceLocation, Integer> gc = new HashMap<>();
        n = buf.readVarInt();
        for (int i = 0; i < n; i++) gc.put(buf.readResourceLocation(), buf.readInt());
        pendingProductTags = tagsIn;
        pendingDrops = dropsIn;
        pendingMoreHabitats = moreIn;
        return new Synced(f, x, food, hab, gc, sc, sl);
    }

    /** Client side: use the server's lists unless this game already read them from disk (singleplayer). */
    public static void applySynced(Synced s) {
        if (fromDisk) return;
        fish = s.fish();
        byBucket = indexBuckets(s.fish());
        crosses = s.crosses();
        foods = s.foods();
        habitats = s.habitats();
        geneColors = s.geneColors();
        scales = s.scales();
        slows = s.slows();
        productTags = pendingProductTags;
        drops = pendingDrops;
        moreHabitats = pendingMoreHabitats;
        loaded = true;
        // JEI may already have built its lists before this arrived (on a server): give it the tank pages now.
        if (IGoByJake.orefishfarm.platform.Platform.get().isModLoaded("jei")) IGoByJake.orefishfarm.compat.jei.OreFishJei.lateRecipes();
        if (IGoByJake.orefishfarm.platform.Platform.get().isModLoaded("roughlyenoughitems")) IGoByJake.orefishfarm.compat.TankRecipes.callIfPresent("IGoByJake.orefishfarm.compat.rei.OreFishRei", "lateRecipes");
    }

    /** The fish a stack is or carries: a plain fish item, a Fish Bucket, or another mod's fish bucket. */
    @Nullable
    public static Fish fish(ItemStack stack) {
        if (stack.isEmpty()) return null;
        Item species = IGoByJake.orefishfarm.FishBucketItem.species(stack);
        if (species != null) return byItem(species);
        Fish b = byBucket.get(stack.getItem());
        if (b != null) return b;
        Fish f = byItem(stack.getItem());
        if (f != null) return f;
        Item own = speciesOfBucket(stack.getItem());
        if (own != null) {
            Fish o = byItem(own);
            if (o != null) return o.bucket() != null ? o : new Fish(o.item(), o.product(), o.growthTicks(), o.breedTime(), o.power(), o.habitat(), stack.getItem(), o.heat());
        }
        // Any other mob bucket (cod, axolotl, another mod's fish): a plain water fish with no product.
        if (stack.getItem() instanceof net.minecraft.world.item.MobBucketItem) {
            return new Fish(stack.getItem(), ItemStack.EMPTY, 0, Config.DEFAULT_BREED_TIME.get().floatValue(), 0, WATER, stack.getItem(), 0);
        }
        return null;
    }

    @Nullable
    public static Fish byItem(Item item) {
        Fish f = fish.get(item);
        if (f != null) return f;
        if (new ItemStack(item).is(TANK_FISH)) return new Fish(item, ItemStack.EMPTY, 0, Config.DEFAULT_BREED_TIME.get().floatValue(), 0, WATER, vanillaBucket(item), 0);
        return null;
    }

    /**
     * The species' own vanilla-style mob bucket, {@code <ns>:<fish>_bucket} (minecraft:cod gives minecraft:cod_bucket),
     * or null. Fish without a bucket of their own in their fish file are caught, bred and drawn in it.
     */
    @Nullable
    public static Item vanillaBucket(Item species) {
        ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(species);
        if (id == null) return null;
        Item b = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), id.getPath() + "_bucket"));
        return b instanceof net.minecraft.world.item.MobBucketItem && !(b instanceof IGoByJake.orefishfarm.FishBucketItem) ? b : null;
    }

    /** The species whose own bucket this is (minecraft:cod_bucket gives minecraft:cod), or null. */
    @Nullable
    private static Item speciesOfBucket(Item bucket) {
        ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(bucket);
        if (id == null || !id.getPath().endsWith("_bucket")) return null;
        Item sp = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), id.getPath().substring(0, id.getPath().length() - 7)));
        return sp != null && sp != net.minecraft.world.item.Items.AIR && vanillaBucket(sp) == bucket ? sp : null;
    }

    /** A live fish in a bucket. */
    public static boolean isBucketed(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item species = IGoByJake.orefishfarm.FishBucketItem.species(stack);
        if (species != null) return !loaded || byItem(species) != null;
        return byBucket.containsKey(stack.getItem()) || stack.getItem() instanceof net.minecraft.world.item.MobBucketItem;
    }

    /**
     * Whether a stack counts as a pipe command's filter item: the same item with the same data, or (for fish, whose
     * stats make every one different) the same species in the same form: any bucket of that species for a bucketed
     * filter. A fish swimming in a tank is named by its bucket and by the plain fish item alike.
     */
    public static boolean sameKind(ItemStack stack, ItemStack filter) {
        if (ItemStack.isSameItemSameComponents(stack, filter)) return true;
        if (!loaded || stack.isEmpty() || filter.isEmpty()) return false;
        Fish a = fish(stack), b = fish(filter);
        if (a == null || b == null || a.item() != b.item()) return false;
        if (isLive(stack) || isLive(filter)) return true; // in a tank or on its way in a pipe: any form names it
        boolean bs = isBucketed(stack), bf = isBucketed(filter);
        if (bs != bf) return false;
        if (bs) return true;
        return stack.getItem() == filter.getItem() && (IGoByJake.orefishfarm.data.FishGenes.has(stack) || IGoByJake.orefishfarm.data.FishGenes.has(filter));
    }

    /** A live fish of a tank or pipe in its bucket, with its stats, genes and look: what scooping it gives. */
    public static ItemStack scooped(ItemStack live) {
        Fish f = fish(live);
        if (f == null) return live.copy();
        ItemStack out = isBucketed(live) ? live.copy() : bucketOf(f);
        if (!isBucketed(live)) { // everything the fish has (stats, look, size), and what the bucket itself says (its species)
            net.minecraft.nbt.CompoundTag own = StackData.get(out), bucket = own == null ? new net.minecraft.nbt.CompoundTag() : own.copy();
            out.applyComponents(live.getComponentsPatch());
            StackData.edit(out, t -> t.merge(bucket));
        }
        FishGenes.clearNewborn(out);
        return out;
    }

    /**
     * A live fish swimming in a tank or pipe: the plain fish item with its stats in its data, no bucket. Only a bucket
     * takes it out alive; any other way out it is a {@link #deadItem}.
     */
    public static boolean isLive(ItemStack stack) {
        return loaded && !stack.isEmpty() && IGoByJake.orefishfarm.data.FishGenes.has(stack) && !isBucketed(stack) && fish(stack) != null;
    }

    /** Whether the fish in this bucket can swim without it: not a mob that has no item of its own (an axolotl). */
    public static boolean leavesBucket(ItemStack bucket) {
        if (!loaded || !isBucketed(bucket)) return false;
        Fish f = fish(bucket);
        return f != null && !(f.item() instanceof net.minecraft.world.item.MobBucketItem);
    }

    /** The fish out of this bucket, as tanks and pipes hold it: the plain fish item with everything the bucket knew. */
    public static ItemStack loose(ItemStack bucket) {
        if (!leavesBucket(bucket)) return bucket.copyWithCount(1);
        ItemStack out = new ItemStack(fish(bucket).item());
        out.applyComponents(bucket.getComponentsPatch());
        IGoByJake.orefishfarm.FishBucketItem.forget(out);
        return out;
    }

    /** What is in your hand when the fish of this bucket has gone into a tank: the water (lava, void) bucket. */
    public static ItemStack bucketLeft(ItemStack bucket) {
        return leavesBucket(bucket) ? new ItemStack(habitat(bucketHabitat(bucket)).bucket()) : ItemStack.EMPTY;
    }

    /** A fish that left its tank without a bucket: dead, so the plain fish item with none of a live fish's data. */
    public static ItemStack deadItem(ItemStack fish) {
        Fish f = fish(fish);
        return f == null ? ItemStack.EMPTY : new ItemStack(f.item());
    }

    /** A fish carried one at a time by pipes, as it is: a bucketed fish, or a newborn (with its stats). */
    public static boolean isSingleFish(ItemStack stack) {
        return loaded && !stack.isEmpty() && fish(stack) != null && (isBucketed(stack) || IGoByJake.orefishfarm.data.FishGenes.has(stack));
    }

    /** Whether a tank takes this stack as a fish: only live, bucketed fish. */
    public static boolean isFish(ItemStack stack) {
        return isBucketed(stack);
    }

    /** The fish's own item, for drawing it. */
    public static ItemStack display(ItemStack stack) {
        Item species = IGoByJake.orefishfarm.FishBucketItem.species(stack);
        if (species != null) return new ItemStack(species);
        Fish b = byBucket.get(stack.getItem());
        if (b != null) return new ItemStack(b.item());
        Item own = speciesOfBucket(stack.getItem());
        return own != null ? new ItemStack(own) : stack;
    }

    /** A live fish of this kind in its bucket: the fish's own mod bucket if it has one, else a Fish Bucket. */
    public static ItemStack bucketOf(Fish f) {
        if (f.bucket() != null) return new ItemStack(f.bucket());
        Item own = vanillaBucket(f.item());
        return own != null ? new ItemStack(own) : IGoByJake.orefishfarm.FishBucketItem.of(f.item());
    }

    /** A plain fish item from before buckets (1.x and 2.0 tanks) becomes a bucketed fish. */
    public static ItemStack wrapLegacy(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() instanceof IGoByJake.orefishfarm.FishBucketItem) return stack;
        if (stack.getItem() instanceof IGoByJake.orefishfarm.FishItem) return IGoByJake.orefishfarm.FishBucketItem.of(stack.getItem());
        return stack;
    }

    /** The container that scoops this fish out of a tank: its habitat's bucket (water, lava or void bucket). */
    public static Item scoop(ItemStack fish) {
        return habitat(habitatOf(fish)).bucket();
    }

    /** A gene's colour from its orefishfarm_gene file, or null. */
    @Nullable
    public static Integer geneColor(ResourceLocation gene) {
        return geneColors.get(gene);
    }

    private static Map<Item, Fish> indexBuckets(Map<Item, Fish> all) {
        Map<Item, Fish> m = new HashMap<>();
        for (Fish f : all.values()) if (f.bucket() != null) m.put(f.bucket(), f);
        return m;
    }

    public static int foodTicks(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        Food f = foods.get(stack.getItem());
        if (f != null) return f.ticks();
        return stack.is(FISH_FOOD) ? Config.DEFAULT_FOOD_TICKS.get() : 0;
    }

    /** The habitat this food makes livable while it is eaten, or null for an ordinary food. */
    @Nullable
    public static ResourceLocation foodHabitat(ItemStack stack) {
        if (stack.isEmpty()) return null;
        Food f = foods.get(stack.getItem());
        return f == null ? null : f.habitat();
    }

    /** Where a fish lives (water if it isn't a known fish). */
    public static ResourceLocation habitatOf(ItemStack fish) {
        Fish f = fish(fish);
        return f == null ? WATER : f.habitat();
    }

    public static Habitat habitat(@Nullable ResourceLocation id) {
        if (id == null) return habitats.getOrDefault(WATER, DEFAULT_WATER);
        id = habitatId(id);
        Habitat h = habitats.get(id);
        if (h != null) return h;
        return id.equals(WATER) ? DEFAULT_WATER : habitats.getOrDefault(WATER, DEFAULT_WATER);
    }

    public static boolean isHabitat(ResourceLocation id) {
        return id.equals(WATER) || habitats.containsKey(id);
    }

    /** The habitat an item converts a tank into, if it is a habitat kit. */
    @Nullable
    public static Habitat habitatForKit(ItemStack stack) {
        if (stack.isEmpty()) return null;
        for (Habitat h : habitats.values()) if (h.kit() != null && stack.is(h.kit())) return h;
        return null;
    }

    public static java.util.Collection<Habitat> allHabitats() {
        return habitats.values();
    }

    /** Display name of a habitat: lang key habitat.<ns>.<path>. */
    public static net.minecraft.network.chat.Component habitatName(ResourceLocation id) {
        return net.minecraft.network.chat.Component.translatable("habitat." + id.getNamespace() + "." + id.getPath());
    }

    public static boolean isFood(ItemStack stack) {
        return !loaded || foodTicks(stack) > 0;
    }

    @Nullable
    public static Cross cross(Item a, Item b) {
        for (Cross c : crosses) if (c.matches(a, b)) return c;
        return null;
    }

    /** The data files this class reads, by listener id (each loader adds them to the server's reloads). */
    public static void reloadListeners(java.util.function.BiConsumer<ResourceLocation, net.minecraft.server.packs.resources.PreparableReloadListener> add) {
        add.accept(ResourceLocation.fromNamespaceAndPath(OreFishFarm.MODID, "fish"), new Listener("orefishfarm_fish", FishData::loadFish));
        add.accept(ResourceLocation.fromNamespaceAndPath(OreFishFarm.MODID, "breeding"), new Listener("orefishfarm_breeding", FishData::loadCrosses));
        add.accept(ResourceLocation.fromNamespaceAndPath(OreFishFarm.MODID, "food"), new Listener("orefishfarm_food", FishData::loadFoods));
        add.accept(ResourceLocation.fromNamespaceAndPath(OreFishFarm.MODID, "habitat"), new Listener("orefishfarm_habitat", FishData::loadHabitats));
        add.accept(ResourceLocation.fromNamespaceAndPath(OreFishFarm.MODID, "gene"), new Listener("orefishfarm_gene", FishData::loadGenes));
        IGoByJake.orefishfarm.tackle.Tackle.reloadListeners(add);
    }

    private interface Loader { void load(Map<ResourceLocation, JsonElement> files); }

    private static final class Listener extends SimpleJsonResourceReloadListener {
        private final Loader loader;
        Listener(String dir, Loader loader) { super(GSON, dir); this.loader = loader; }
        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            this.loader.load(files);
            loaded = true;
            fromDisk = true;
        }
    }

    @Nullable
    private static Item item(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null || !net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(rl)) return null;
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(rl);
    }

    /** {"item": "...", "count": n} or just "id". Null if the item isn't installed. */
    @Nullable
    private static ItemStack stack(JsonElement e) {
        if (e.isJsonPrimitive()) {
            Item i = item(e.getAsString());
            return i == null ? null : new ItemStack(i);
        }
        JsonObject o = e.getAsJsonObject();
        Item i = item(GsonHelper.getAsString(o, "item"));
        return i == null ? null : new ItemStack(i, GsonHelper.getAsInt(o, "count", 1));
    }

    private static void loadFish(Map<ResourceLocation, JsonElement> files) {
        Map<Item, Fish> out = new HashMap<>();
        Map<Item, Shear> shearOut = new HashMap<>();
        Map<Item, Float> scaleOut = new HashMap<>();
        Map<Item, ResourceLocation> tagOut = new HashMap<>();
        Map<Item, List<Drop>> dropOut = new HashMap<>();
        Map<Item, Float> haulOut = new HashMap<>();
        Map<Item, Float> slowOut = new HashMap<>();
        Map<Item, WildGenes> wildOut = new HashMap<>();
        Map<Item, List<ResourceLocation>> moreOut = new HashMap<>();
        files.forEach((id, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                Item f = item(GsonHelper.getAsString(o, "fish"));
                if (f == null) return;
                ItemStack product = ItemStack.EMPTY;
                if (o.has("product")) {
                    ItemStack p = stack(o.get("product"));
                    if (p == null) return; // product from a mod that isn't installed: skip the whole fish
                    product = p;
                }
                ResourceLocation hab = WATER;
                if (o.has("habitat") && o.get("habitat").isJsonArray()) {
                    // A list: every habitat it can live in, its own first.
                    List<ResourceLocation> all = new ArrayList<>(ids(o.getAsJsonArray("habitat")));
                    all.replaceAll(FishData::habitatId);
                    if (!all.isEmpty()) {
                        hab = all.get(0);
                        if (all.size() > 1) moreOut.put(f, List.copyOf(all.subList(1, all.size())));
                    }
                } else if (o.has("habitat")) hab = habitatId(ResourceLocation.parse(GsonHelper.getAsString(o, "habitat")));
                Item bucket = o.has("bucket") ? item(GsonHelper.getAsString(o, "bucket")) : null;
                out.put(f, new Fish(f, product, 0,
                        breedTime(o) * Math.max(0.01F, GsonHelper.getAsFloat(o, "slow", 1F)), GsonHelper.getAsInt(o, "power", 0), hab, bucket,
                        GsonHelper.getAsFloat(o, "heat", 0F)));
                if (o.has("scale")) scaleOut.put(f, Mth.clamp(GsonHelper.getAsFloat(o, "scale"), 0.25F, 4F));
                if (o.has("slow")) slowOut.put(f, Math.max(0.01F, GsonHelper.getAsFloat(o, "slow")));
                if (o.has("haul")) haulOut.put(f, Math.max(0F, GsonHelper.getAsFloat(o, "haul")));
                if (o.has("wild_genes")) {
                    JsonObject w = GsonHelper.getAsJsonObject(o, "wild_genes");
                    List<ResourceLocation> g = ids(GsonHelper.getAsJsonArray(w, "one_of"));
                    if (!g.isEmpty()) wildOut.put(f, new WildGenes(Mth.clamp(GsonHelper.getAsFloat(w, "chance", 1F), 0F, 1F), g,
                            w.has("liquid") ? GsonHelper.getAsString(w, "liquid") : null));
                }
                if (o.has("product_tag")) tagOut.put(f, ResourceLocation.parse(GsonHelper.getAsString(o, "product_tag")));
                if (o.has("products")) {
                    List<Drop> dl = new ArrayList<>();
                    for (JsonElement e : GsonHelper.getAsJsonArray(o, "products")) {
                        JsonObject d = e.getAsJsonObject();
                        ItemStack di = stack(d);
                        if (di == null) continue; // an item from a mod that isn't installed
                        dl.add(new Drop(di, Math.max(0, GsonHelper.getAsInt(d, "weight", 1)),
                                d.has("food") ? GsonHelper.getAsString(d, "food") : null,
                                d.has("traits") ? ids(GsonHelper.getAsJsonArray(d, "traits")) : List.of()));
                    }
                    if (!dl.isEmpty()) dropOut.put(f, dl);
                }
                if (o.has("shear")) {
                    JsonObject sh = GsonHelper.getAsJsonObject(o, "shear");
                    Item drop = item(GsonHelper.getAsString(sh, "item"));
                    int min = Math.max(0, GsonHelper.getAsInt(sh, "min", 1));
                    if (drop != null) shearOut.put(f, new Shear(drop, min, Math.max(min, GsonHelper.getAsInt(sh, "max", min)),
                            Math.max(20, GsonHelper.getAsInt(sh, "regrow", 6000))));
                }
            } catch (Exception ex) {
                LOG.error("Bad fish file {}: {}", id, ex.getMessage());
            }
        });
        fish = out;
        shears = shearOut;
        scales = scaleOut;
        productTags = tagOut;
        drops = dropOut;
        hauls = haulOut;
        slows = slowOut;
        wildGenes = wildOut;
        moreHabitats = moreOut;
        byBucket = indexBuckets(out);
        LOG.info("Ore Fish Farm: {} fish", out.size());
    }

    private static void loadCrosses(Map<ResourceLocation, JsonElement> files) {
        List<Cross> out = new ArrayList<>();
        files.forEach((id, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                JsonArray p = GsonHelper.getAsJsonArray(o, "parents");
                Item a = parentItem(p.get(0)), b = parentItem(p.get(1));
                JsonElement re = o.get("result");
                ItemStack r = re != null && re.isJsonPrimitive() ? stackOf(re.getAsString()) : stack(re);
                if (a == null || b == null || r == null) { LOG.warn("Breeding file {} names a fish that isn't there; skipped", id); return; }
                java.util.LinkedHashSet<ResourceLocation> traits = new java.util.LinkedHashSet<>();
                if (o.has("traits")) traits.addAll(ids(GsonHelper.getAsJsonArray(o, "traits")));
                if (o.has("requires")) traits.addAll(ids(GsonHelper.getAsJsonArray(o, "requires")));
                traits.addAll(parentGenes(p.get(0)));
                traits.addAll(parentGenes(p.get(1)));
                out.add(new Cross(a, b, r, new ArrayList<>(traits), GsonHelper.getAsFloat(o, "chance", -1F)));
            } catch (Exception ex) {
                LOG.error("Bad breeding file {}: {}", id, ex.getMessage());
            }
        });
        out.sort(java.util.Comparator.comparingInt((Cross c) -> c.traits().size()).reversed());
        crosses = out;
        LOG.info("Ore Fish Farm: {} breeding recipes", out.size());
    }

    /** breed_time in seconds; an old file's breed_chance 0 still means "never breeds". */
    private static float breedTime(JsonObject o) {
        if (o.has("breed_time")) return Math.max(0, GsonHelper.getAsFloat(o, "breed_time"));
        if (o.has("breed_chance") && GsonHelper.getAsFloat(o, "breed_chance") <= 0) return 0;
        return Config.DEFAULT_BREED_TIME.get();
    }

    @Nullable
    private static ItemStack stackOf(String id) {
        Item i = item(id);
        return i == null ? null : new ItemStack(i);
    }

    @Nullable
    private static Item parentItem(JsonElement e) {
        if (e.isJsonPrimitive()) return item(e.getAsString());
        JsonObject o = e.getAsJsonObject();
        return item(GsonHelper.getAsString(o, o.has("fish") ? "fish" : "species"));
    }

    private static List<ResourceLocation> parentGenes(JsonElement e) {
        if (e.isJsonPrimitive() || !e.getAsJsonObject().has("genes")) return List.of();
        return ids(GsonHelper.getAsJsonArray(e.getAsJsonObject(), "genes"));
    }

    public static java.util.Set<ResourceLocation> habitatIds() {
        return habitats.keySet();
    }

    /** Habitat ids that moved: the acid tank came from Quicreate, whose files and old tanks still name it. */
    public static ResourceLocation habitatId(ResourceLocation id) {
        return id.getPath().equals("acid") && id.getNamespace().equals("quicreate") ? ACID : id;
    }

    private static List<ResourceLocation> ids(JsonArray a) {
        List<ResourceLocation> out = new ArrayList<>();
        for (JsonElement e : a) out.add(ResourceLocation.parse(e.getAsString()));
        return out;
    }

    private static void loadGenes(Map<ResourceLocation, JsonElement> files) {
        Map<ResourceLocation, Integer> out = new HashMap<>();
        files.forEach((id, json) -> {
            try {
                String c = GsonHelper.getAsString(json.getAsJsonObject(), "color").replace("#", "");
                out.put(id, Integer.parseInt(c, 16) & 0xFFFFFF);
            } catch (Exception ex) {
                LOG.error("Bad gene file {}: {}", id, ex.getMessage());
            }
        });
        geneColors = out;
    }

    private static void loadFoods(Map<ResourceLocation, JsonElement> files) {
        Map<Item, Food> out = new HashMap<>();
        files.forEach((id, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                Item i = item(GsonHelper.getAsString(o, "item"));
                ResourceLocation hab = o.has("habitat") ? habitatId(ResourceLocation.parse(GsonHelper.getAsString(o, "habitat"))) : null;
                if (i != null) out.put(i, new Food(Math.max(1, GsonHelper.getAsInt(o, "ticks", 4800)), hab));
            } catch (Exception ex) {
                LOG.error("Bad fish food file {}: {}", id, ex.getMessage());
            }
        });
        foods = out;
    }

    private static void loadHabitats(Map<ResourceLocation, JsonElement> files) {
        Map<ResourceLocation, Habitat> out = new HashMap<>();
        files.forEach((id, json) -> {
            if (!habitatId(id).equals(id)) return; // it has moved here
            try {
                JsonObject o = json.getAsJsonObject();
                if (o.has("bucket") && item(GsonHelper.getAsString(o, "bucket")) == null) return; // its mod isn't installed
                String look = GsonHelper.getAsString(o, "look", "water");
                if (!look.equals("water") && !look.equals("lava") && !look.equals("void")) look = "water";
                String c = GsonHelper.getAsString(o, "color", "#3F9FE4").replace("#", "");
                Item kit = o.has("kit") ? item(GsonHelper.getAsString(o, "kit")) : null;
                Item bucket = o.has("bucket") ? item(GsonHelper.getAsString(o, "bucket")) : null;
                Item empty = o.has("empty") ? item(GsonHelper.getAsString(o, "empty")) : null;
                if (bucket == null) bucket = net.minecraft.world.item.Items.WATER_BUCKET;
                if (empty == null) empty = net.minecraft.world.item.Items.BUCKET;
                out.put(id, new Habitat(id, look, Integer.parseInt(c, 16) & 0xFFFFFF, kit, bucket, empty));
            } catch (Exception ex) {
                LOG.error("Bad habitat file {}: {}", id, ex.getMessage());
            }
        });
        if (!out.containsKey(WATER)) out.put(WATER, DEFAULT_WATER);
        habitats = out;
    }
}
