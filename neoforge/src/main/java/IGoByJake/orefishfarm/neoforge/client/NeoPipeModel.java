package IGoByJake.orefishfarm.neoforge.client;

import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.client.TankExtrasModel;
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

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** The Pipe Tank's block model, its water as see-through as the tanks'. */
public class NeoPipeModel extends DelegateBlockStateModel implements DynamicBlockStateModel {
    /** Every part of the pipes' models, and how it is drawn. */
    private static final Map<BlockModelPart, BlockModelPart> PARTS = Collections.synchronizedMap(new IdentityHashMap<>());

    public NeoPipeModel(BlockStateModel base) {
        super(base);
    }

    /** Wraps every pipe state's model. */
    public static void wrap(ModelEvent.ModifyBakingResult event) {
        PARTS.clear();
        var models = event.getBakingResult().blockStateModels();
        for (BlockState state : Registry.PIPE_TANK.get().getStateDefinition().getPossibleStates()) {
            BlockStateModel base = models.get(state);
            if (base != null && !(base instanceof NeoPipeModel)) models.put(state, new NeoPipeModel(base));
        }
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockModelPart> parts) {
        List<BlockModelPart> all = new ArrayList<>();
        this.delegate.collectParts(level, pos, state, random, all);
        for (BlockModelPart p : all) parts.add(PARTS.computeIfAbsent(p, Part::of));
    }

    /** A part with other quads, by the side they are culled with (6 = never). */
    private record Part(BlockModelPart as, List<BakedQuad>[] quads) implements BlockModelPart {
        @SuppressWarnings("unchecked")
        static Part of(BlockModelPart as) {
            List<BakedQuad>[] quads = new List[7];
            for (int i = 0; i < 7; i++) quads[i] = as.getQuads(i == 6 ? null : Direction.values()[i]).stream().map(TankExtrasModel::pipeWater).toList();
            return new Part(as, quads);
        }

        @Override
        public List<BakedQuad> getQuads(@org.jetbrains.annotations.Nullable Direction side) {
            return this.quads[side == null ? 6 : side.ordinal()];
        }

        @Override
        public boolean useAmbientOcclusion() {
            return this.as.useAmbientOcclusion();
        }

        @Override
        public TextureAtlasSprite particleIcon() {
            return this.as.particleIcon();
        }

        @Override
        public ChunkSectionLayer getRenderType(BlockState state) {
            return this.as.getRenderType(state);
        }
    }
}
