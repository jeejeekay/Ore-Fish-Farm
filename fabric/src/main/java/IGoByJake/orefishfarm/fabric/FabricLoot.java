package IGoByJake.orefishfarm.fabric;

import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.loot.FishingLoot;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.Reader;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fabric's side of the fishing loot changes (Forge runs them as global loot modifiers): which table is rolling (so
 * the changes know a fishing table), and the fish_in_fishing list from
 * data/orefishfarm/loot_modifiers/fish_in_fishing.json, the same file Forge reads.
 */
public final class FabricLoot {
    private static final Logger LOG = LogUtils.getLogger();
    private static volatile Map<LootTable, ResourceLocation> ids = new IdentityHashMap<>();

    private FabricLoot() {}

    /** The id a loaded table was read from, or null. */
    @Nullable
    public static ResourceLocation idOf(LootTable table) {
        return ids.get(table);
    }

    /** After the server starts or reloads its data packs. */
    static void indexTables(MinecraftServer server) {
        Map<LootTable, ResourceLocation> map = new IdentityHashMap<>();
        var key = net.minecraft.core.registries.Registries.LOOT_TABLE;
        for (ResourceLocation id : server.reloadableRegistries().getKeys(key))
            map.put(server.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(key, id)), id);
        ids = map;
    }

    /** Reads the fish_in_fishing list (a Forge loot modifier file; only its "fish" list matters here). */
    static final class FishList extends SimplePreparableReloadListener<List<FishingLoot.Entry>> {
        private static final ResourceLocation FILE = OreFishFarm.id("loot_modifiers/fish_in_fishing.json");

        @Override
        protected List<FishingLoot.Entry> prepare(ResourceManager resources, ProfilerFiller profiler) {
            List<FishingLoot.Entry> out = new ArrayList<>();
            var res = resources.getResource(FILE);
            if (res.isEmpty()) return out;
            try (Reader r = res.get().openAsReader()) {
                JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                if (!o.has("fish")) return out;
                for (JsonElement e : GsonHelper.getAsJsonArray(o, "fish")) {
                    JsonObject f = e.getAsJsonObject();
                    Item item = BuiltInRegistries.ITEM.getValue(ResourceLocation.parse(GsonHelper.getAsString(f, "item")));
                    if (item == Items.AIR) continue;
                    out.add(new FishingLoot.Entry(item, GsonHelper.getAsFloat(f, "chance")));
                }
            } catch (Exception ex) {
                LOG.warn("Ore Fish Farm: couldn't read {}: {}", FILE, ex.toString());
            }
            return out;
        }

        @Override
        protected void apply(List<FishingLoot.Entry> list, ResourceManager resources, ProfilerFiller profiler) {
            FishingLoot.fishInFishing = List.copyOf(list);
        }
    }
}
