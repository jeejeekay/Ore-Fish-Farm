package IGoByJake.orefishfarm.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Reads every {@code data/<ns>/<folder>/*.json} as plain JSON on each data reload and hands them over by id. Items can't
 * be made into stacks until Minecraft has given them their data again, at the end of the reload (since 26.1), so the files
 * wait until each loader calls {@link #ready} then.
 */
public final class JsonReload extends SimplePreparableReloadListener<Map<Identifier, JsonElement>> {
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    /** Read, not handed over yet: by folder, in the order they were read. */
    private static final java.util.Map<String, Runnable> WAITING = new java.util.LinkedHashMap<>();
    private final String folder;
    private final FileToIdConverter files;
    private final Consumer<Map<Identifier, JsonElement>> use;

    public JsonReload(String folder, Consumer<Map<Identifier, JsonElement>> use) {
        this.folder = folder;
        this.files = FileToIdConverter.json(folder);
        this.use = use;
    }

    @Override
    protected Map<Identifier, JsonElement> prepare(ResourceManager resources, ProfilerFiller profiler) {
        Map<Identifier, JsonElement> out = new HashMap<>();
        this.files.listMatchingResources(resources).forEach((file, resource) -> {
            try (Reader r = resource.openAsReader()) {
                out.put(this.files.fileToId(file), JsonParser.parseReader(r));
            } catch (Exception e) {
                LOG.error("Couldn't read {}: {}", file, e.toString());
            }
        });
        return out;
    }

    @Override
    protected void apply(Map<Identifier, JsonElement> found, ResourceManager resources, ProfilerFiller profiler) {
        synchronized (WAITING) {
            WAITING.put(this.folder, () -> this.use.accept(found));
        }
    }

    /** The items have their data: hands over what was read. */
    public static void ready() {
        List<Runnable> all;
        synchronized (WAITING) {
            all = List.copyOf(WAITING.values());
            WAITING.clear();
        }
        all.forEach(Runnable::run);
    }
}
