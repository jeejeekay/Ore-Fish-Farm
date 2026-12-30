package IGoByJake.orefishfarm.fabric.client;

import IGoByJake.orefishfarm.client.TankExtrasModel;
import IGoByJake.orefishfarm.fabric.FabricTankBlockEntity;
import IGoByJake.orefishfarm.platform.ClientPlatform;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.api.rendering.data.v1.RenderAttachedBlockView;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.function.Supplier;

/**
 * The fish tank's block model on Fabric (see {@link TankExtrasModel}): the block state's own parts and the coil on
 * the cutout layer, the outer glass on the block's own layer (tripwire, set by the client entry point), the liquid
 * and inner glass on the translucent layer. The shape comes from the block entity's render data.
 */
public class FabricTankModel extends ForwardingBakedModel {
    private static RenderMaterial cutout, layer, translucent;

    public FabricTankModel(BakedModel base) {
        this.wrapped = base;
    }

    @SuppressWarnings("deprecation")
    private static void materials() {
        if (cutout != null) return;
        Renderer r = RendererAccess.INSTANCE.getRenderer();
        if (r == null) return;
        cutout = r.materialFinder().blendMode(0, BlendMode.CUTOUT).disableAo(0, true).find();
        layer = r.materialFinder().blendMode(0, BlendMode.DEFAULT).disableAo(0, true).find();
        translucent = r.materialFinder().blendMode(0, BlendMode.TRANSLUCENT).disableAo(0, true).find();
    }

    @Override
    public boolean isVanillaAdapter() {
        return false;
    }

    @Override
    public boolean useAmbientOcclusion() {
        return false;
    }

    @Override
    public void emitBlockQuads(BlockAndTintGetter level, BlockState state, BlockPos pos, Supplier<RandomSource> random, RenderContext context) {
        materials();
        if (cutout == null) {
            super.emitBlockQuads(level, state, pos, random, context);
            return;
        }
        Object data = level instanceof RenderAttachedBlockView v ? v.getBlockEntityRenderAttachment(pos) : null;
        FabricTankBlockEntity.Look look = data instanceof FabricTankBlockEntity.Look l ? l : null;
        QuadEmitter out = context.getEmitter();

        emitModel(out, this.wrapped, state, random.get(), cutout);
        if (look != null && look.coil()) emitModel(out, ClientPlatform.get().model(TankExtrasModel.COIL), state, random.get(), cutout);

        List<BakedQuad>[][] quads = TankExtrasModel.quads(state, look == null ? null : look.shape());
        for (int side = 0; side < 7; side++) {
            Direction cull = side == 6 ? null : Direction.values()[side];
            for (BakedQuad q : quads[1][side]) out.fromVanilla(q, translucent, cull).emit();
        }
        for (int side = 0; side < 7; side++) for (BakedQuad q : quads[0][side]) out.fromVanilla(q, layer, side == 6 ? null : Direction.values()[side]).emit();
    }

    /**
     * Sodium 0.5 without Indium has no Fabric renderer and never asks for the quads above, only for these: all on the
     * block's own layer, and without knowing the tank's corners or coil. Not perfect, but a tank with glass and water.
     */
    @Override
    public List<BakedQuad> getQuads(@org.jetbrains.annotations.Nullable BlockState state, @org.jetbrains.annotations.Nullable Direction side, RandomSource random) {
        List<BakedQuad> base = super.getQuads(state, side, random);
        if (state == null || RendererAccess.INSTANCE.hasRenderer()) return base;
        List<BakedQuad>[][] quads = TankExtrasModel.quads(state, TankExtrasModel.guess(state));
        int slot = side == null ? 6 : side.ordinal();
        return TankExtrasModel.concat(TankExtrasModel.concat(base, quads[1][slot]), quads[0][slot]);
    }

    private static void emitModel(QuadEmitter out, BakedModel model, BlockState state, RandomSource random, RenderMaterial material) {
        for (Direction d : Direction.values()) for (BakedQuad q : model.getQuads(state, d, random)) out.fromVanilla(q, material, d).emit();
        for (BakedQuad q : model.getQuads(state, null, random)) out.fromVanilla(q, material, null).emit();
    }
}
