package IGoByJake.orefishfarm;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModFileInfo;
import net.minecraftforge.forgespi.language.IModInfo;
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
 *   <li>{@link #BRASS}: the Sea Brass (id brasszino) and its brass scale (and spawn egg).</li>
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

    private Metals() {}

    static boolean hasIngot(String metal) {
        for (IModFileInfo info : ModList.get().getModFiles()) {
            String mod = info.getMods().stream().map(IModInfo::getModId).findFirst().orElse("?");
            if (info.getMods().stream().anyMatch(m -> m.getModId().equals(OreFishFarm.MODID) || m.getModId().equals("minecraft")))
                continue;
            var file = info.getFile();
            try {
                for (String tag : new String[]{"data/forge/tags/items/ingots/" + metal + ".json",
                        "data/c/tags/items/ingots/" + metal + ".json", "data/c/tags/items/" + metal + "_ingots.json"}) {
                    if (tagHasIngot(file.findResource(tag))) {
                        LOG.info("Ore Fish Farm: {} ingot found in {} ({}): its fish are in", metal, mod, tag);
                        return true;
                    }
                }
                Path assets = file.findResource("assets");
                if (Files.isDirectory(assets)) {
                    try (Stream<Path> spaces = Files.list(assets)) {
                        for (Path ns : (Iterable<Path>) spaces::iterator) {
                            String space = ns.getFileName().toString().replace("/", "");
                            if (loaded(space) && Files.exists(ns.resolve("models/item/" + metal + "_ingot.json"))) {
                                LOG.info("Ore Fish Farm: {} ingot found in {} ({}:{}_ingot): its fish are in", metal, mod, space, metal);
                                return true;
                            }
                        }
                    }
                }
            } catch (Exception e) {
                LOG.debug("Ore Fish Farm: couldn't look for a {} ingot in {}: {}", metal, mod, e.toString());
            }
        }
        LOG.info("Ore Fish Farm: no mod adds a {} ingot, so its fish are left out", metal);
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
        return namespace.equals("minecraft") || ModList.get().isLoaded(namespace);
    }
}
