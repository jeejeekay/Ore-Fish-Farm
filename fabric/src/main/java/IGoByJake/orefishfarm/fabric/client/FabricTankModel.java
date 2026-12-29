package IGoByJake.orefishfarm.fabric.client;

import IGoByJake.orefishfarm.client.TankExtrasModel;
import IGoByJake.orefishfarm.fabric.FabricTankBlockEntity;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * The fish tank's block model on Fabric (see {@link TankExtrasModel}): the block state's own parts and the coil on
 * the cutout layer, the outer glass on the block's own layer (tripwire, set by the client entry point), the liquid
 * and inner glass on the translucent layer. The shape comes from the block entity's render data.
 */
public class FabricTankModel extends net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel {
    public FabricTankModel(BlockStateModel base) {
        super(base);
    }

    static final net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey<BlockStateModel> COIL = net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey.create(TankExtrasModel.COIL::toString);

    @Override
    public void emitQuads(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, java.util.function.Predicate<@org.jetbrains.annotations.Nullable Direction> culled) {
        Object data = level == null ? null : level.getBlockEntityRenderData(pos);
        FabricTankBlockEntity.Look look = data instanceof FabricTankBlockEntity.Look l ? l : null;

        emitModel(out, this.wrapped, random);
        if (look != null && look.coil()) emitModel(out, net.minecraft.client.Minecraft.getInstance().getModelManager().getModel(COIL), random);

        List<BakedQuad>[][] quads = TankExtrasModel.quads(state, look == null ? null : look.shape());
        for (int side = 0; side < 7; side++) {
            Direction cull = side == 6 ? null : Direction.values()[side];
            for (BakedQuad q : quads[0][side]) emit(out, q, null, cull);
            for (BakedQuad q : quads[1][side]) emit(out, q, ChunkSectionLayer.TRANSLUCENT, cull);
        }
    }

    private static void emitModel(QuadEmitter out, @org.jetbrains.annotations.Nullable BlockStateModel model, RandomSource random) {
        if (model == null) return;
        for (var part : model.collectParts(random)) {
            for (Direction d : Direction.values()) for (BakedQuad q : part.getQuads(d)) emit(out, q, ChunkSectionLayer.CUTOUT, d);
            for (BakedQuad q : part.getQuads(null)) emit(out, q, ChunkSectionLayer.CUTOUT, null);
        }
    }

    /** One quad on this layer (null = the block's own, tripwire), without ambient occlusion. */
    private static void emit(QuadEmitter out, BakedQuad q, @org.jetbrains.annotations.Nullable ChunkSectionLayer layer, @org.jetbrains.annotations.Nullable Direction cull) {
        int c = TankExtrasModel.color(q);
        out.fromBakedQuad(q).color(c, c, c, c).cullFace(cull).renderLayer(layer).ambientOcclusion(net.fabricmc.fabric.api.util.TriState.FALSE).emit();
    }
}
