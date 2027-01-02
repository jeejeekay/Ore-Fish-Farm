package IGoByJake.orefishfarm.fabric.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import IGoByJake.orefishfarm.client.GlassMode;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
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
 * doesn't). Used for the Pipe Tank's parts (glass on the block's own layer, water translucent, rims cutout) and the tank's base,
 * floor and decor, so a block's parts each sit on their own layer as on Forge.
 */
public class FabricLayerModel extends ForwardingBakedModel {
    private final String layer;

    public FabricLayerModel(BakedModel base, String layer) {
        this.wrapped = base;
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

    /** orefishfarm:glass = the block's own layer (the client entry point puts these blocks on tripwire, or see GlassMode). */
    @SuppressWarnings("deprecation")
    private static RenderMaterial material(String layer) {
        return MATERIALS.computeIfAbsent(layer, k -> {
            Renderer r = RendererAccess.INSTANCE.getRenderer();
            if (r == null) return null;
            BlendMode mode = switch (k) {
                case "minecraft:translucent" -> BlendMode.TRANSLUCENT;
                case "minecraft:cutout" -> BlendMode.CUTOUT;
                case "minecraft:cutout_mipped" -> BlendMode.CUTOUT_MIPPED;
                case "minecraft:solid" -> BlendMode.SOLID;
                default -> BlendMode.DEFAULT;
            };
            return r.materialFinder().blendMode(0, mode).find();
        });
    }

    @Override
    public boolean isVanillaAdapter() {
        return false;
    }

    @Override
    public void emitBlockQuads(BlockAndTintGetter level, BlockState state, BlockPos pos, Supplier<RandomSource> random, RenderContext context) {
        RenderMaterial m = material(this.layer);
        if (m == null) {
            super.emitBlockQuads(level, state, pos, random, context);
            return;
        }
        QuadEmitter out = context.getEmitter();
        for (Direction d : Direction.values()) for (BakedQuad q : this.wrapped.getQuads(state, d, random.get())) out.fromVanilla(IGoByJake.orefishfarm.client.TankExtrasModel.pipeWater(glass(q)), m, d).emit();
        for (BakedQuad q : this.wrapped.getQuads(state, null, random.get())) out.fromVanilla(IGoByJake.orefishfarm.client.TankExtrasModel.pipeWater(glass(q)), m, null).emit();
    }

    private BakedQuad glass(BakedQuad q) {
        return this.layer.equals("orefishfarm:glass") ? GlassMode.glass(q) : q;
    }

    /** Asked for only by Sodium 0.5 without Indium (no Fabric renderer). */
    @Override
    public java.util.List<BakedQuad> getQuads(@org.jetbrains.annotations.Nullable BlockState state, @org.jetbrains.annotations.Nullable Direction side, RandomSource random) {
        java.util.List<BakedQuad> quads = super.getQuads(state, side, random).stream().map(IGoByJake.orefishfarm.client.TankExtrasModel::pipeWater).toList();
        return GlassMode.NOW == GlassMode.LAST && this.layer.equals("orefishfarm:glass") ? quads.stream().map(GlassMode::glass).toList() : quads;
    }
}
