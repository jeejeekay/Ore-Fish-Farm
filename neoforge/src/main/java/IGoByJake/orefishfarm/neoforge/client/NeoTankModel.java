package IGoByJake.orefishfarm.neoforge.client;

import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.client.TankExtrasModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;

import java.util.List;

/**
 * The fish tank's block model on NeoForge (see {@link TankExtrasModel}): the block state's own parts plus the coil,
 * glass and liquid, from the block entity's model data, each part on its own layer.
 */
public class NeoTankModel extends DelegateBlockStateModel implements DynamicBlockStateModel {
    /** The block's shape ({@code TankBlockEntity#modelShape}). */
    public static final ModelProperty<Integer> EXTRAS = new ModelProperty<>();
    /** Whether this block shows the power aquarium's Charge Harvester. */
    public static final ModelProperty<Boolean> COIL = new ModelProperty<>();
    private static final StandaloneModelKey<BlockStateModel> COIL_MODEL = new StandaloneModelKey<>(TankExtrasModel.COIL::toString);

    public NeoTankModel(BlockStateModel base) {
        super(base);
    }

    public static void register(ModelEvent.RegisterStandalone event) {
        event.register(COIL_MODEL, SimpleUnbakedStandaloneModel.blockStateModel(TankExtrasModel.COIL));
    }

    /** Wraps every fish tank state's model. */
    public static void wrap(ModelEvent.ModifyBakingResult event) {
        var models = event.getBakingResult().blockStateModels();
        for (BlockState state : Registry.FISH_TANK.get().getStateDefinition().getPossibleStates()) {
            BlockStateModel base = models.get(state);
            if (base != null && !(base instanceof NeoTankModel)) models.put(state, new NeoTankModel(base));
        }
        TankExtrasModel.clearCache();
    }

    /** Quads by the side they are culled with (6 = never), all on one layer, without ambient occlusion (it would shade glass and water darker toward every corner). */
    private record Layer(List<BakedQuad>[] quads, ChunkSectionLayer type, TextureAtlasSprite particleIcon) implements BlockModelPart {
        @Override
        public List<BakedQuad> getQuads(@org.jetbrains.annotations.Nullable Direction side) {
            return this.quads[side == null ? 6 : side.ordinal()];
        }

        @Override
        public boolean useAmbientOcclusion() {
            return false;
        }

        @Override
        public ChunkSectionLayer getRenderType(BlockState state) {
            return this.type;
        }
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockModelPart> parts) {
        ModelData data = level.getModelData(pos);
        this.delegate.collectParts(level, pos, state, random, parts);
        if (Boolean.TRUE.equals(data.get(COIL))) {
            BlockStateModel coil = Minecraft.getInstance().getModelManager().getStandaloneModel(COIL_MODEL);
            if (coil != null) coil.collectParts(level, pos, state, random, parts);
        }
        List<BakedQuad>[][] baked = TankExtrasModel.quads(state, data.get(EXTRAS));
        TextureAtlasSprite particle = this.delegate.particleIcon(level, pos, state);
        parts.add(new Layer(tinted(baked[1]), ChunkSectionLayer.TRANSLUCENT, particle));
        parts.add(new Layer(baked[0], IGoByJake.orefishfarm.client.GlassMode.NOW == IGoByJake.orefishfarm.client.GlassMode.OWN_LAYER ? ChunkSectionLayer.TRIPWIRE : ChunkSectionLayer.TRANSLUCENT, particle));
    }

    /** The quad as see-through as {@link TankExtrasModel#color} says. */
    static BakedQuad clear(BakedQuad q) {
        int c = TankExtrasModel.color(q);
        return c == -1 ? q : new BakedQuad(q.position0(), q.position1(), q.position2(), q.position3(), q.packedUV0(), q.packedUV1(), q.packedUV2(), q.packedUV3(),
                q.tintIndex(), q.direction(), q.sprite(), q.shade(), q.lightEmission(), q.bakedNormals(), net.neoforged.neoforge.client.model.quad.BakedColors.of(c), q.hasAmbientOcclusion());
    }

    private static final java.util.Map<List<BakedQuad>[], List<BakedQuad>[]> TINTED = new java.util.WeakHashMap<>();

    /** The same quads with lava and water see-through ({@link TankExtrasModel#color}). */
    @SuppressWarnings("unchecked")
    private static synchronized List<BakedQuad>[] tinted(List<BakedQuad>[] sides) {
        return TINTED.computeIfAbsent(sides, k -> {
            List<BakedQuad>[] out = new List[7];
            for (int i = 0; i < 7; i++) out[i] = k[i].stream().map(NeoTankModel::clear).toList();
            return out;
        });
    }
}
