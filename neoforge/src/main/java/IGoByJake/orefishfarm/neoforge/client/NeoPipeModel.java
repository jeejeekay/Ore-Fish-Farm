package IGoByJake.orefishfarm.neoforge.client;

import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.client.GlassMode;
import IGoByJake.orefishfarm.client.GlassOnWater;
import IGoByJake.orefishfarm.client.TankExtrasModel;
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
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Pipe Tank's block model, its water as see-through as the tanks'. For renderer mods (see {@link GlassMode}) also in this order:
 * rims and caps cut out, then the water, then the glass over it, on the translucent layer.
 */
public class NeoPipeModel extends BakedModelWrapper<BakedModel> {
    /** 0 to 6: cut out, by cull side (6 = none); 7: translucent. */
    private volatile List<BakedQuad>[] parts;

    public NeoPipeModel(BakedModel base) {
        super(base);
    }

    /** Wraps every pipe state's model. */
    public static void wrap(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        for (BlockState state : Registry.PIPE_TANK.get().getStateDefinition().getPossibleStates()) {
            var key = BlockModelShaper.stateToModelLocation(state);
            BakedModel base = models.get(key);
            if (base != null && !(base instanceof NeoPipeModel)) models.put(key, new NeoPipeModel(base));
        }
    }

    @SuppressWarnings("unchecked")
    private List<BakedQuad>[] parts(BlockState state) {
        List<BakedQuad>[] p = this.parts;
        if (p != null) return p;
        p = new List[8];
        List<BakedQuad> water = new ArrayList<>(), glass = new ArrayList<>();
        for (int k = 0; k < 7; k++) {
            p[k] = new ArrayList<>();
            for (BakedQuad q : this.originalModel.getQuads(state, k == 6 ? null : Direction.values()[k], RandomSource.create(42L), ModelData.EMPTY, null)) {
                String sprite = q.getSprite().contents().name().getPath();
                (sprite.startsWith("block/pipe_glass") ? glass : sprite.equals("block/water_still") ? water : p[k]).add(q);
            }
        }
        p[7] = new ArrayList<>(water.stream().map(TankExtrasModel::pipeWater).toList());
        if (GlassMode.NOW == GlassMode.ON_WATER) p[7].addAll(GlassOnWater.glass(glass, water));
        else for (BakedQuad q : glass) p[7].add(GlassMode.glass(q));
        return this.parts = p;
    }

    @Override
    public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, @NotNull RandomSource rand,
                                             @NotNull ModelData data, @Nullable RenderType renderType) {
        if (GlassMode.NOW == GlassMode.OWN_LAYER) return this.originalModel.getQuads(state, side, rand, data, renderType).stream().map(TankExtrasModel::pipeWater).toList();
        if (state == null || renderType == null) return super.getQuads(state, side, rand, data, renderType);
        if (renderType == RenderType.cutout()) return parts(state)[side == null ? 6 : side.ordinal()];
        return renderType == RenderType.translucent() && side == null ? parts(state)[7] : List.of();
    }

    @Override
    public @NotNull ChunkRenderTypeSet getRenderTypes(@NotNull BlockState state, @NotNull RandomSource rand, @NotNull ModelData data) {
        if (GlassMode.NOW == GlassMode.OWN_LAYER) return this.originalModel.getRenderTypes(state, rand, data);
        return ChunkRenderTypeSet.of(RenderType.cutout(), RenderType.translucent());
    }
}
