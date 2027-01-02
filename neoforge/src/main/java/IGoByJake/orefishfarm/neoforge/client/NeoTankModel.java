package IGoByJake.orefishfarm.neoforge.client;

import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.client.TankExtrasModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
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
 * glass and liquid, from the block entity's model data.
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

    private static final int FLAGS = BakedQuad.FLAG_TRANSLUCENT | BakedQuad.FLAG_ANIMATED;

    /** The glass and liquid: quads by the side they are culled with (6 = never), without ambient occlusion (it would shade glass and water darker toward every corner). */
    private record Layer(List<BakedQuad>[] quads, Material.Baked particleMaterial) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@org.jetbrains.annotations.Nullable Direction side) {
            return this.quads[side == null ? 6 : side.ordinal()];
        }

        @Override
        public boolean useAmbientOcclusion() {
            return false;
        }

        @Override
        public int materialFlags() {
            return FLAGS;
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public int materialFlags() {
        return super.materialFlags() | FLAGS;
    }

    @Override
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return super.materialFlags(level, pos, state) | FLAGS;
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        ModelData data = level.getModelData(pos);
        this.delegate.collectParts(level, pos, state, random, parts);
        if (Boolean.TRUE.equals(data.get(COIL))) {
            BlockStateModel coil = Minecraft.getInstance().getModelManager().getStandaloneModel(COIL_MODEL);
            if (coil != null) coil.collectParts(level, pos, state, random, parts);
        }
        parts.add(new Layer(tinted(TankExtrasModel.quads(state, data.get(EXTRAS))), this.delegate.particleMaterial(level, pos, state)));
    }

    private static final java.util.Map<List<BakedQuad>[], List<BakedQuad>[]> TINTED = new java.util.WeakHashMap<>();

    /** The same quads with lava and water see-through ({@link TankExtrasModel#color}). */
    @SuppressWarnings("unchecked")
    private static synchronized List<BakedQuad>[] tinted(List<BakedQuad>[] sides) {
        return TINTED.computeIfAbsent(sides, k -> {
            List<BakedQuad>[] out = new List[7];
            for (int i = 0; i < 7; i++) out[i] = k[i].stream().map(q -> {
                int c = TankExtrasModel.color(q);
                return c == -1 ? q : new BakedQuad(q.position0(), q.position1(), q.position2(), q.position3(), q.packedUV0(), q.packedUV1(), q.packedUV2(), q.packedUV3(),
                        q.direction(), q.materialInfo(), q.bakedNormals(), net.neoforged.neoforge.client.model.quad.BakedColors.of(c));
            }).toList();
            return out;
        });
    }
}
