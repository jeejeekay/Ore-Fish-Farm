package IGoByJake.orefishfarm.fabric.client;

import IGoByJake.orefishfarm.client.TankExtrasModel;
import IGoByJake.orefishfarm.fabric.FabricTankBlockEntity;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * The fish tank's block model on Fabric (see {@link TankExtrasModel}): the block state's own parts, the coil, and the
 * glass and liquid. The shape comes from the block entity's render data.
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

        List<BakedQuad>[] quads = TankExtrasModel.quads(state, look == null ? null : look.shape());
        for (int side = 0; side < 7; side++) for (BakedQuad q : quads[side]) emit(out, q, side == 6 ? null : Direction.values()[side]);
    }

    private static final int FLAGS = BakedQuad.FLAG_TRANSLUCENT | BakedQuad.FLAG_ANIMATED;

    @Override
    public int materialFlags() {
        return super.materialFlags() | FLAGS;
    }

    @Override
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return super.materialFlags(level, pos, state, random) | FLAGS;
    }

    private static List<net.minecraft.client.renderer.block.dispatch.BlockStateModelPart> parts(BlockStateModel model, RandomSource random) {
        List<net.minecraft.client.renderer.block.dispatch.BlockStateModelPart> out = new java.util.ArrayList<>();
        model.collectParts(random, out);
        return out;
    }

    private static void emitModel(QuadEmitter out, @org.jetbrains.annotations.Nullable BlockStateModel model, RandomSource random) {
        if (model == null) return;
        for (var part : parts(model, random)) {
            for (Direction d : Direction.values()) for (BakedQuad q : part.getQuads(d)) emit(out, q, d);
            for (BakedQuad q : part.getQuads(null)) emit(out, q, null);
        }
    }

    /** One quad, without ambient occlusion. */
    private static void emit(QuadEmitter out, BakedQuad q, @org.jetbrains.annotations.Nullable Direction cull) {
        int c = TankExtrasModel.color(q);
        out.fromBakedQuad(q).color(c, c, c, c).cullFace(cull).ambientOcclusion(net.fabricmc.fabric.api.util.TriState.FALSE).emit();
    }
}
