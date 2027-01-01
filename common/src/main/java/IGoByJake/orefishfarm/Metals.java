package IGoByJake.orefishfarm;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/**
 * Which optional metals another installed mod adds, worked out once at startup (before anything is registered), so
 * the fish that shed them only exist when the metal does:
 * <ul>
 *   <li>{@link #ZINC}: the Sturgzinc and its zinc scale (and spawn egg);</li>
 *   <li>{@link #BRASS}: the Sea Brass and its brass scale (and spawn egg).</li>
 *   <li>{@link #RUBBER}: the Rubber Snail. Rubber counts as there when another mod's files tag an item as rubber
 *       ({@link #RUBBER_TAGS}); what the snail sheds is {@code #orefishfarm:rubber}, which gathers those tags.</li>
 * </ul>
 * A metal counts as there when some other mod's files have an ingot for it, in tag form (an entry naming an installed
 * mod in {@code forge:ingots/<metal>}, {@code c:ingots/<metal>} or {@code c:<metal>_ingots}) or in item form (a
 * {@code <metal>_ingot} item model). Tags are not loaded yet at startup, so this reads the mods' own files; an ingot
 * added only by a datapack or script is not seen.
 */
public final class Metals {
    private static final Logger LOG = LogUtils.getLogger();

    public static final boolean ZINC = hasIngot("zinc");
    public static final boolean BRASS = hasIngot("brass");
    /** Keep in step with data/orefishfarm/tags/items/rubber.json. */
    private static final String[] RUBBER_TAGS = {"orefishfarm/tags/items/rubber", "forge/tags/items/rubber", "forge/tags/items/ingots/rubber",
            "c/tags/items/rubber", "c/tags/items/rubbers", "c/tags/items/ingots/rubber", "c/tags/items/rubber_ingots"};
    public static final boolean RUBBER = hasRubber();
    /** Ad Astra's fish (Calorcanth, Desh Snapper, Oarstrum, Shardine) and the Sturganium only exist with the mod whose metal they shed. */
    public static final boolean AD_ASTRA = loaded("ad_astra");
    public static final boolean ALEXS_CAVES = loaded("alexscaves");

    private Metals() {}

    static boolean hasIngot(String metal) {
        for (var mod : IGoByJake.orefishfarm.platform.Platform.get().modRoots().entrySet()) {
            String id = mod.getKey();
            if (id.equals(OreFishFarm.MODID) || id.equals("minecraft")) continue;
            for (Path root : mod.getValue()) {
                try {
                    for (String tag : new String[]{"data/forge/tags/items/ingots/" + metal + ".json",
                            "data/c/tags/items/ingots/" + metal + ".json", "data/c/tags/items/" + metal + "_ingots.json"}) {
                        if (tagHasIngot(root.resolve(tag))) {
                            LOG.info("Ore Fish Farm: {} ingot found in {} ({}): its fish are in", metal, id, tag);
                            return true;
                        }
                    }
                    Path assets = root.resolve("assets");
                    if (Files.isDirectory(assets)) {
                        try (Stream<Path> spaces = Files.list(assets)) {
                            for (Path ns : (Iterable<Path>) spaces::iterator) {
                                String space = ns.getFileName().toString().replace("/", "");
                                if (loaded(space) && Files.exists(ns.resolve("models/item/" + metal + "_ingot.json"))) {
                                    LOG.info("Ore Fish Farm: {} ingot found in {} ({}:{}_ingot): its fish are in", metal, id, space, metal);
                                    return true;
                                }
                            }
                        }
                    }
                } catch (Exception e) {
                    LOG.debug("Ore Fish Farm: couldn't look for a {} ingot in {}: {}", metal, id, e.toString());
                }
            }
        }
        LOG.info("Ore Fish Farm: no mod adds a {} ingot, so its fish are left out", metal);
        return false;
    }

    private static boolean hasRubber() {
        for (var mod : IGoByJake.orefishfarm.platform.Platform.get().modRoots().entrySet()) {
            if (mod.getKey().equals(OreFishFarm.MODID)) continue;
            for (Path root : mod.getValue()) for (String tag : RUBBER_TAGS) {
                try {
                    if (!tagHasIngot(root.resolve("data/" + tag + ".json"))) continue;
                    LOG.info("Ore Fish Farm: rubber found in {} ({}): the Rubber Snail is in", mod.getKey(), tag);
                    return true;
                } catch (Exception e) {
                    LOG.debug("Ore Fish Farm: couldn't look for rubber in {}: {}", mod.getKey(), e.toString());
                }
            }
        }
        LOG.info("Ore Fish Farm: no mod tags an item as rubber, so the Rubber Snail is left out");
        return false;
    }

    /** Whether this tag file lists at least one item of an installed mod (nested tags don't count). */
    private static boolean tagHasIngot(Path tag) throws Exception {
        if (!Files.isRegularFile(tag)) return false;
        try (Reader r = Files.newBufferedReader(tag)) {
            JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
            if (!o.has("values")) return false;
            for (JsonElement v : o.getAsJsonArray("values")) {
                String id = v.isJsonObject() ? v.getAsJsonObject().get("id").getAsString() : v.getAsString();
                if (id.startsWith("#")) continue;
                int c = id.indexOf(':');
                if (loaded(c < 0 ? "minecraft" : id.substring(0, c))) return true;
            }
        }
        return false;
    }

    private static boolean loaded(String namespace) {
        return namespace.equals("minecraft") || IGoByJake.orefishfarm.platform.Platform.get().isModLoaded(namespace);
    }
}
