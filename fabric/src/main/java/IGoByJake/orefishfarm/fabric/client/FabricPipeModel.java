package IGoByJake.orefishfarm.fabric.client;

import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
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

import java.util.function.Predicate;

/**
 * The Pipe Tank's block model on Fabric: water on the translucent layer, rims cut out, glass on the block's own layer
 * (tripwire, set by the client entry point, drawn after the water). NeoForge reads the same from the parts' JSON.
 */
public class FabricPipeModel extends WrapperBlockStateModel {
    private static RenderMaterial rim, glass, water;

    public FabricPipeModel(BlockStateModel base) {
        super(base);
    }

    private static RenderMaterial material(BakedQuad q) {
        if (rim == null) {
            var r = Renderer.get();
            glass = r.materialFinder().blendMode(BlendMode.DEFAULT).find();
            water = r.materialFinder().blendMode(BlendMode.TRANSLUCENT).find();
            rim = r.materialFinder().blendMode(BlendMode.CUTOUT).find();
        }
        String sprite = q.sprite().contents().name().getPath();
        return sprite.startsWith("block/pipe_glass") ? glass : sprite.equals("block/water_still") ? water : rim;
    }

    @Override
    public void emitQuads(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<@org.jetbrains.annotations.Nullable Direction> culled) {
        for (var part : this.wrapped.collectParts(random)) {
            for (Direction d : Direction.values()) for (BakedQuad q : part.getQuads(d)) out.fromVanilla(IGoByJake.orefishfarm.client.TankExtrasModel.pipeWater(q), material(q), d).emit();
            for (BakedQuad q : part.getQuads(null)) out.fromVanilla(IGoByJake.orefishfarm.client.TankExtrasModel.pipeWater(q), material(q), null).emit();
        }
    }
}
