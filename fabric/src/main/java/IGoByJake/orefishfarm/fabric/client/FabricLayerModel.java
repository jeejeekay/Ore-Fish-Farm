package IGoByJake.orefishfarm.fabric.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * A block model part drawn on the layer its JSON names in "render_type" (Forge reads that key itself; Fabric
 * doesn't). Used for the Pipe Tank's parts (glass on tripwire, water translucent, rims cutout) and the tank's base,
 * floor and decor, so a block's parts each sit on their own layer as on Forge.
 */
public class FabricLayerModel extends net.minecraft.client.resources.model.DelegateBakedModel {
    private final String layer;

    public FabricLayerModel(BakedModel base, String layer) {
        super(base);
        this.layer = layer;
    }

    /** "render_type" of every block model of this mod that has one, by model id. Read while models load. */
    public static Map<ResourceLocation, String> readLayers(ResourceManager resources) {
        Map<ResourceLocation, String> out = new HashMap<>();
        resources.listResources("models/block", p -> p.getNamespace().equals("orefishfarm") && p.getPath().endsWith(".json")).forEach((file, res) -> {
            try (Reader r = res.openAsReader()) {
                JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                if (!o.has("render_type")) return;
                String path = file.getPath().substring("models/".length(), file.getPath().length() - ".json".length());
                out.put(ResourceLocation.fromNamespaceAndPath(file.getNamespace(), path), o.get("render_type").getAsString());
            } catch (Exception ignored) {
            }
        });
        return out;
    }

    private static final Map<String, RenderMaterial> MATERIALS = new HashMap<>();

    /** tripwire = the block's own layer (the client entry point puts these blocks on tripwire). */
    private static RenderMaterial material(String layer) {
        return MATERIALS.computeIfAbsent(layer, k -> {
        Renderer r = Renderer.get();
            BlendMode mode = switch (k) {
                case "minecraft:translucent" -> BlendMode.TRANSLUCENT;
                case "minecraft:cutout" -> BlendMode.CUTOUT;
                case "minecraft:cutout_mipped" -> BlendMode.CUTOUT_MIPPED;
                case "minecraft:solid" -> BlendMode.SOLID;
                default -> BlendMode.DEFAULT;
            };
            return r.materialFinder().blendMode(mode).find();
        });
    }

    @Override
    public boolean isVanillaAdapter() {
        return false;
    }

    @Override
    public void emitBlockQuads(QuadEmitter out, BlockAndTintGetter level, BlockState state, BlockPos pos, Supplier<RandomSource> random, java.util.function.Predicate<@org.jetbrains.annotations.Nullable Direction> culled) {
        RenderMaterial m = material(this.layer);
        for (Direction d : Direction.values()) for (BakedQuad q : this.parent.getQuads(state, d, random.get())) out.fromVanilla(IGoByJake.orefishfarm.client.TankExtrasModel.pipeWater(q), m, d).emit();
        for (BakedQuad q : this.parent.getQuads(state, null, random.get())) out.fromVanilla(IGoByJake.orefishfarm.client.TankExtrasModel.pipeWater(q), m, null).emit();
    }
}
