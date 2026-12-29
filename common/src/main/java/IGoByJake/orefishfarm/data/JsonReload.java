package IGoByJake.orefishfarm.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Reads every {@code data/<ns>/<folder>/*.json} as plain JSON on each data reload and hands them over by id. */
public final class JsonReload extends SimplePreparableReloadListener<Map<ResourceLocation, JsonElement>> {
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    private final FileToIdConverter files;
    private final Consumer<Map<ResourceLocation, JsonElement>> use;

    public JsonReload(String folder, Consumer<Map<ResourceLocation, JsonElement>> use) {
        this.files = FileToIdConverter.json(folder);
        this.use = use;
    }

    @Override
    protected Map<ResourceLocation, JsonElement> prepare(ResourceManager resources, ProfilerFiller profiler) {
        Map<ResourceLocation, JsonElement> out = new HashMap<>();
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
    protected void apply(Map<ResourceLocation, JsonElement> found, ResourceManager resources, ProfilerFiller profiler) {
        this.use.accept(found);
    }
}
