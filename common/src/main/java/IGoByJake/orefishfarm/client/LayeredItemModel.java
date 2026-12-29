package IGoByJake.orefishfarm.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import org.joml.Vector3fc;

import java.util.List;
import java.util.function.Supplier;

/**
 * Item model type {@code orefishfarm:layers}: models drawn cut out, then models drawn translucent over them, with one
 * colour for everything tinted. The tanks' items: frame, sand and plants first, then water and glass (all of it on
 * one translucent layer drew parts in the wrong order). Which is which comes from the textures since 26.1.
 */
public record LayeredItemModel(List<Baked> cutout, List<Baked> translucent, int tint) implements ItemModel {
    @Override
    public void update(ItemStackRenderState state, ItemStack stack, ItemModelResolver resolver, ItemDisplayContext ctx, @Nullable ClientLevel level, @Nullable ItemOwner entity, int seed) {
        state.appendModelIdentityElement(this);
        state.setAnimated(); // water
        for (Baked m : this.cutout) layer(state, m, ctx);
        for (Baked m : this.translucent) layer(state, m, ctx);
    }

    /** One model's quads and how it is held and lit. */
    record Baked(net.minecraft.client.resources.model.geometry.ItemQuads quads, ModelRenderProperties look, Supplier<Vector3fc[]> extents) {
        static Baked of(ModelBaker baker, Identifier id) {
            ResolvedModel m = baker.getModel(id);
            var textures = m.getTopTextureSlots();
            List<BakedQuad> quads = m.bakeTopGeometry(textures, baker, BlockModelRotation.IDENTITY).getAll();
            Vector3fc[] extents = corners(quads);
            return new Baked(net.minecraft.client.resources.model.geometry.ItemQuads.split(quads), ModelRenderProperties.fromResolvedModel(baker, m, textures), () -> extents);
        }
    }

    /** The points the model reaches, for how big it is on screens. */
    private static Vector3fc[] corners(List<BakedQuad> quads) {
        java.util.Set<Vector3fc> out = new java.util.HashSet<>();
        for (BakedQuad q : quads) for (int i = 0; i < 4; i++) out.add(q.position(i));
        return out.toArray(Vector3fc[]::new);
    }

    private void layer(ItemStackRenderState state, Baked model, ItemDisplayContext ctx) {
        var layer = state.newLayer();
        layer.tintLayers().add(0xFF000000 | this.tint);
        model.look.applyToLayer(layer, ctx);
        layer.setExtents(model.extents);
        layer.setQuads(model.quads);
    }

    public record Unbaked(List<Identifier> cutout, List<Identifier> translucent, int tint) implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.listOf().fieldOf("cutout").forGetter(Unbaked::cutout),
                Identifier.CODEC.listOf().fieldOf("translucent").forGetter(Unbaked::translucent),
                Codec.INT.optionalFieldOf("tint", 0xFFFFFF).forGetter(Unbaked::tint)).apply(i, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() {
            return CODEC;
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            this.cutout.forEach(resolver::markDependency);
            this.translucent.forEach(resolver::markDependency);
        }

        @Override
        public ItemModel bake(BakingContext context, org.joml.Matrix4fc turn) {
            return new LayeredItemModel(this.cutout.stream().map(id -> Baked.of(context.blockModelBaker(), id)).toList(), this.translucent.stream().map(id -> Baked.of(context.blockModelBaker(), id)).toList(), this.tint);
        }
    }
}
