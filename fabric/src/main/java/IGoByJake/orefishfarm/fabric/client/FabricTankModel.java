package IGoByJake.orefishfarm.fabric.client;

import IGoByJake.orefishfarm.client.TankExtrasModel;
import IGoByJake.orefishfarm.fabric.FabricTankBlockEntity;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockStateModel;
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
    private static RenderMaterial cutout, layer, translucent;

    public FabricTankModel(BlockStateModel base) {
        super(base);
    }

    private static void materials() {
        if (cutout != null) return;
        Renderer r = Renderer.get();
        cutout = r.materialFinder().blendMode(BlendMode.CUTOUT).ambientOcclusion(net.fabricmc.fabric.api.util.TriState.FALSE).find();
        layer = r.materialFinder().blendMode(BlendMode.DEFAULT).ambientOcclusion(net.fabricmc.fabric.api.util.TriState.FALSE).find();
        translucent = r.materialFinder().blendMode(BlendMode.TRANSLUCENT).ambientOcclusion(net.fabricmc.fabric.api.util.TriState.FALSE).find();
    }

    static final net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey<BlockStateModel> COIL = net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey.create(TankExtrasModel.COIL::toString);

    @Override
    public void emitQuads(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, java.util.function.Predicate<@org.jetbrains.annotations.Nullable Direction> culled) {
        materials();
        Object data = level == null ? null : level.getBlockEntityRenderData(pos);
        FabricTankBlockEntity.Look look = data instanceof FabricTankBlockEntity.Look l ? l : null;

        emitModel(out, this.wrapped, random, cutout);
        if (look != null && look.coil()) emitModel(out, net.minecraft.client.Minecraft.getInstance().getModelManager().getModel(COIL), random, cutout);

        List<BakedQuad>[][] quads = TankExtrasModel.quads(state, look == null ? null : look.shape());
        for (int side = 0; side < 7; side++) {
            Direction cull = side == 6 ? null : Direction.values()[side];
            for (BakedQuad q : quads[0][side]) out.fromVanilla(q, layer, cull).emit();
            for (BakedQuad q : quads[1][side]) out.fromVanilla(q, translucent, cull).emit();
        }
    }

    private static void emitModel(QuadEmitter out, @org.jetbrains.annotations.Nullable BlockStateModel model, RandomSource random, RenderMaterial material) {
        if (model == null) return;
        for (var part : model.collectParts(random)) {
            for (Direction d : Direction.values()) for (BakedQuad q : part.getQuads(d)) out.fromVanilla(q, material, d).emit();
            for (BakedQuad q : part.getQuads(null)) out.fromVanilla(q, material, null).emit();
        }
    }
}
