package IGoByJake.orefishfarm.tackle;

import IGoByJake.orefishfarm.OreFishFarm;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tackle: one piece (hook, float or sinker) clipped onto a fishing rod. Each piece stands for a tech age and
 * raises the chance of certain fish in certain liquids and dimensions; there is one slot, so nothing stacks.
 * <p>What a piece does is data: {@code data/<ns>/orefishfarm_tackle/<name>.json}
 * <pre>{ "item": "orefishfarm:squid_spinner",
 *   "bonuses": [ { "fish": "orefishfarm:ironpaima", "chance": 0.06, "liquid": "water", "dimension": "minecraft:overworld" } ] }</pre>
 * {@code liquid} (water, lava, void or acid) and {@code dimension} are optional; without a dimension it works in every one.
 * {@code "item": "minecraft:fishing_rod"} gives bonuses to any rod, tackle or not. {@code "planet_liquid": true} drops the
 * bonus when the config's planetLiquids is off. Bonuses are tried in order; the first
 * that rolls replaces the catch (the {@code orefishfarm:tackle} loot modifier).
 * <p>Any item in {@code #orefishfarm:tackle} can be clipped on. The piece is kept on the rod in the rod's NBT
 * ({@link #KEY}), with its own damage. Items in {@code #orefishfarm:custom_bobber} change the cast bobber's look to
 * {@code <ns>:textures/entity/bobber/<path>.png}. A piece in {@code #orefishfarm:lava_tackle} or
 * {@code #orefishfarm:void_tackle} makes its rod fish lava or the void instead of water (see FishingEvents).
 */
public final class Tackle {
    public static final String KEY = "OreFishTackle";
    public static final TagKey<Item> TACKLE = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, new ResourceLocation(OreFishFarm.MODID, "tackle"));
    public static final TagKey<Item> CUSTOM_BOBBER = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, new ResourceLocation(OreFishFarm.MODID, "custom_bobber"));
    /** Tackle that makes its rod fish lava, and only lava (the Obsidian Sinker). */
    public static final TagKey<Item> LAVA_TACKLE = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, new ResourceLocation(OreFishFarm.MODID, "lava_tackle"));
    /** Tackle that makes its rod fish the void, and only the void (the Chorus Float). */
    public static final TagKey<Item> VOID_TACKLE = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, new ResourceLocation(OreFishFarm.MODID, "void_tackle"));
    private static final Logger LOG = LogUtils.getLogger();

    public record Bonus(Item fish, float chance, @Nullable String liquid, @Nullable ResourceLocation dimension) {
        boolean at(String in, ResourceLocation dim) {
            return (this.liquid == null || this.liquid.equals(in)) && (this.dimension == null || this.dimension.equals(dim));
        }
    }

    private static Map<Item, List<Bonus>> bonuses = Map.of();

    private Tackle() {
    }

    public static boolean isRod(ItemStack stack) {
        return !stack.isEmpty() && IGoByJake.orefishfarm.platform.Platform.get().isFishingRod(stack);
    }

    public static boolean isTackle(ItemStack stack) {
        return !stack.isEmpty() && stack.is(TACKLE);
    }

    /** The piece on this rod, or empty. */
    public static ItemStack get(ItemStack rod) {
        CompoundTag tag = rod.getTag();
        if (tag == null || !tag.contains(KEY)) return ItemStack.EMPTY;
        return ItemStack.of(tag.getCompound(KEY));
    }

    /** Puts a piece on the rod (or takes it off, for an empty stack). */
    public static void set(ItemStack rod, ItemStack tackle) {
        if (tackle.isEmpty()) {
            CompoundTag tag = rod.getTag();
            if (tag != null) {
                tag.remove(KEY);
                if (tag.isEmpty()) rod.setTag(null);
            }
        } else {
            ItemStack one = tackle.copyWithCount(1);
            rod.getOrCreateTag().put(KEY, one.save(new CompoundTag()));
        }
    }

    /** The rod a player is fishing with: main hand first, like vanilla. */
    public static ItemStack rodOf(Player player) {
        ItemStack main = player.getMainHandItem();
        if (isRod(main)) return main;
        ItemStack off = player.getOffhandItem();
        return isRod(off) ? off : ItemStack.EMPTY;
    }

    /** Every tackle piece and its bonuses (for JEI). */
    public static Map<Item, List<Bonus>> all() {
        return bonuses;
    }

    /** Whether this side has the tackle data (sent from the server on login and reload). */
    public static boolean loaded() {
        return loaded;
    }

    private static boolean loaded;

    /** The server's tackle data, sent to clients so JEI can show it. */
    public record Synced(Map<Item, List<Bonus>> data) {}

    /**
     * The message for a joining player. It carries the real list: some loaders hand a message straight to the client in
     * singleplayer, where an empty one wiped the list the server itself reads (NeoForge 1.20.4, up to 1.10.1).
     */
    public static Synced synced() {
        return new Synced(bonuses);
    }

    public static void write(net.minecraft.network.FriendlyByteBuf buf) {
        buf.writeVarInt(bonuses.size());
        bonuses.forEach((item, list) -> {
            buf.writeResourceLocation(BuiltInRegistries.ITEM.getKey(item));
            buf.writeVarInt(list.size());
            for (Bonus b : list) {
                buf.writeResourceLocation(BuiltInRegistries.ITEM.getKey(b.fish()));
                buf.writeFloat(b.chance());
                buf.writeUtf(b.liquid() == null ? "" : b.liquid());
                buf.writeUtf(b.dimension() == null ? "" : b.dimension().toString());
            }
        });
    }

    public static Synced read(net.minecraft.network.FriendlyByteBuf buf) {
        Map<Item, List<Bonus>> out = new HashMap<>();
        int n = buf.readVarInt();
        for (int i = 0; i < n; i++) {
            Item item = BuiltInRegistries.ITEM.get(buf.readResourceLocation());
            int m = buf.readVarInt();
            List<Bonus> list = new ArrayList<>();
            for (int j = 0; j < m; j++) {
                Item fish = BuiltInRegistries.ITEM.get(buf.readResourceLocation());
                float chance = buf.readFloat();
                String liquid = buf.readUtf(), dim = buf.readUtf();
                list.add(new Bonus(fish, chance, liquid.isEmpty() ? null : liquid, dim.isEmpty() ? null : new ResourceLocation(dim)));
            }
            out.put(item, List.copyOf(list));
        }
        return new Synced(Map.copyOf(out));
    }

    public static void applySynced(Synced s) {
        bonuses = s.data();
        loaded = true;
        if (IGoByJake.orefishfarm.platform.Platform.get().isModLoaded("jei")) IGoByJake.orefishfarm.compat.jei.OreFishJei.lateTackle();
        if (IGoByJake.orefishfarm.platform.Platform.get().isModLoaded("roughlyenoughitems")) IGoByJake.orefishfarm.compat.TankRecipes.callIfPresent("IGoByJake.orefishfarm.compat.rei.OreFishRei", "lateTackle");
    }

    /**
     * What a cast here can bring up besides the table's own catch: the piece's bonuses, then those any rod has (the file
     * whose item is {@code minecraft:fishing_rod}), leaving out fish the piece already offers here.
     */
    public static List<Bonus> bonusesAt(ItemStack tackle, String liquid, ResourceLocation dimension) {
        List<Bonus> out = new ArrayList<>();
        for (Bonus b : bonusesOf(tackle)) if (b.at(liquid, dimension)) out.add(b);
        int own = out.size();
        for (Bonus b : bonuses.getOrDefault(net.minecraft.world.item.Items.FISHING_ROD, List.of())) {
            if (!b.at(liquid, dimension)) continue;
            boolean had = false;
            for (int i = 0; i < own; i++) had |= out.get(i).fish() == b.fish();
            if (!had) out.add(b);
        }
        return out;
    }

    public static List<Bonus> bonusesOf(ItemStack tackle) {
        return tackle.isEmpty() ? List.of() : bonuses.getOrDefault(tackle.getItem(), List.of());
    }

    public static void reloadListeners(java.util.function.BiConsumer<ResourceLocation, net.minecraft.server.packs.resources.PreparableReloadListener> add) {
        add.accept(new ResourceLocation(IGoByJake.orefishfarm.OreFishFarm.MODID, "tackle"), new Listener());
    }

    private static final class Listener extends SimpleJsonResourceReloadListener {
        Listener() {
            super(new com.google.gson.Gson(), "orefishfarm_tackle");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<Item, List<Bonus>> out = new HashMap<>();
            files.forEach((id, json) -> {
                try {
                    JsonObject o = json.getAsJsonObject();
                    Item item = BuiltInRegistries.ITEM.get(new ResourceLocation(GsonHelper.getAsString(o, "item")));
                    List<Bonus> list = new ArrayList<>();
                    for (JsonElement e : GsonHelper.getAsJsonArray(o, "bonuses", new com.google.gson.JsonArray())) {
                        JsonObject b = e.getAsJsonObject();
                        ResourceLocation fishId = new ResourceLocation(GsonHelper.getAsString(b, "fish"));
                        if (!BuiltInRegistries.ITEM.containsKey(fishId)) continue; // a fish from a mod that isn't here
                        if (GsonHelper.getAsBoolean(b, "planet_liquid", false) && !IGoByJake.orefishfarm.Config.PLANET_LIQUIDS.get()) continue;
                        String liquid = b.has("liquid") ? GsonHelper.getAsString(b, "liquid") : null;
                        ResourceLocation dim = b.has("dimension") ? new ResourceLocation(GsonHelper.getAsString(b, "dimension")) : null;
                        list.add(new Bonus(BuiltInRegistries.ITEM.get(fishId), GsonHelper.getAsFloat(b, "chance"), liquid, dim));
                    }
                    out.put(item, List.copyOf(list));
                } catch (RuntimeException ex) {
                    LOG.error("Bad tackle file {}: {}", id, ex.getMessage());
                }
            });
            bonuses = Map.copyOf(out);
            loaded = true;
        }
    }
}
