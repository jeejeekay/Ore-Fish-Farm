package IGoByJake.orefishfarm.neoforge.client;

import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.client.GlassMode;
import IGoByJake.orefishfarm.client.TankExtrasModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The fish tank's block model on NeoForge (see {@link TankExtrasModel}): the block state's own model plus the coil,
 * glass and liquid, from the block entity's model data.
 */
public class NeoTankModel extends BakedModelWrapper<BakedModel> {
    /** The block's shape ({@code TankBlockEntity#modelShape}). */
    public static final ModelProperty<Integer> EXTRAS = new ModelProperty<>();
    /** Whether this block shows the power aquarium's Charge Harvester. */
    public static final ModelProperty<Boolean> COIL = new ModelProperty<>();

    public NeoTankModel(BakedModel base) {
        super(base);
    }

    /** Wraps every fish tank state's model. */
    public static void wrap(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        for (BlockState state : Registry.FISH_TANK.get().getStateDefinition().getPossibleStates()) {
            var key = BlockModelShaper.stateToModelLocation(state);
            BakedModel base = models.get(key);
            if (base != null && !(base instanceof NeoTankModel)) models.put(key, new NeoTankModel(base));
        }
        TankExtrasModel.clearCache();
    }

    @Override
    public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, @NotNull RandomSource rand,
                                             @NotNull ModelData data, @Nullable RenderType renderType) {
        List<BakedQuad> base = super.getQuads(state, side, rand, data, renderType);
        if (state == null) return base;
        if ((renderType == null || renderType == RenderType.cutout()) && Boolean.TRUE.equals(data.get(COIL))) {
            BakedModel coil = Minecraft.getInstance().getModelManager().getModel(net.minecraft.client.resources.model.ModelResourceLocation.standalone(TankExtrasModel.COIL));
            base = TankExtrasModel.concat(base, coil.getQuads(state, side, rand, ModelData.EMPTY, RenderType.cutout()));
        }
        boolean own = GlassMode.NOW == GlassMode.OWN_LAYER; // else the outer glass is on the translucent layer too, after the liquid
        boolean glass = renderType == null || renderType == (own ? RenderType.tripwire() : RenderType.translucent()), liquid = renderType == null || renderType == RenderType.translucent();
        if (!glass && !liquid) return base;
        List<BakedQuad>[][] baked = TankExtrasModel.quads(state, data.get(EXTRAS));
        int slot = side == null ? 6 : side.ordinal();
        List<BakedQuad> add = glass && liquid ? TankExtrasModel.concat(baked[1][slot], baked[0][slot]) : baked[glass ? 0 : 1][slot];
        if (add.isEmpty()) return base;
        if (base.isEmpty()) return add;
        return TankExtrasModel.concat(base, add);
    }

    /** No ambient occlusion: it would shade glass and water darker toward every corner. */
    @Override
    public boolean useAmbientOcclusion() {
        return false;
    }

    @Override
    public @NotNull ChunkRenderTypeSet getRenderTypes(@NotNull BlockState state, @NotNull RandomSource rand, @NotNull ModelData data) {
        return ChunkRenderTypeSet.union(super.getRenderTypes(state, rand, data), GlassMode.NOW == GlassMode.OWN_LAYER ? ChunkRenderTypeSet.of(RenderType.cutout(), RenderType.translucent(), RenderType.tripwire()) : ChunkRenderTypeSet.of(RenderType.cutout(), RenderType.translucent()));
    }
}
