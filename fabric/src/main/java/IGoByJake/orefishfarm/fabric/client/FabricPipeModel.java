package IGoByJake.orefishfarm.fabric.client;

import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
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
    public FabricPipeModel(BlockStateModel base) {
        super(base);
    }

    /** The layer a quad's picture belongs on; null = the block's own (tripwire). */
    @org.jetbrains.annotations.Nullable
    private static ChunkSectionLayer layer(BakedQuad q) {
        String sprite = q.sprite().contents().name().getPath();
        return sprite.startsWith("block/pipe_glass") ? null : sprite.equals("block/water_still") ? ChunkSectionLayer.TRANSLUCENT : ChunkSectionLayer.CUTOUT;
    }

    private static QuadEmitter color(QuadEmitter out, int c) {
        return out.color(c, c, c, c);
    }

    @Override
    public void emitQuads(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<@org.jetbrains.annotations.Nullable Direction> culled) {
        for (var part : this.wrapped.collectParts(random)) {
            for (Direction d : Direction.values()) for (BakedQuad q : part.getQuads(d)) color(out.fromBakedQuad(q), IGoByJake.orefishfarm.client.TankExtrasModel.color(q)).cullFace(d).renderLayer(layer(q)).emit();
            for (BakedQuad q : part.getQuads(null)) color(out.fromBakedQuad(q), IGoByJake.orefishfarm.client.TankExtrasModel.color(q)).cullFace(null).renderLayer(layer(q)).emit();
        }
    }
}
