package IGoByJake.orefishfarm.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.item.BlockModelWrapper;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import org.joml.Vector3f;

import java.util.List;
import java.util.function.Supplier;

/**
 * Item model type {@code orefishfarm:layers}: models drawn cut out, then models drawn translucent over them, with one
 * colour for everything tinted. The tanks' items: frame, sand and plants first, then water and glass (all of it on
 * one translucent layer drew parts in the wrong order).
 */
public record LayeredItemModel(List<Baked> cutout, List<Baked> translucent, int tint) implements ItemModel {
    @Override
    public void update(ItemStackRenderState state, ItemStack stack, ItemModelResolver resolver, ItemDisplayContext ctx, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
        state.appendModelIdentityElement(this);
        state.setAnimated(); // water
        for (Baked m : this.cutout) layer(state, m, ctx, Sheets.cutoutBlockSheet());
        for (Baked m : this.translucent) layer(state, m, ctx, Sheets.translucentItemSheet());
    }

    /** One model's quads and how it is held and lit. */
    record Baked(List<BakedQuad> quads, ModelRenderProperties look, Supplier<Vector3f[]> extents) {
        static Baked of(ModelBaker baker, ResourceLocation id) {
            ResolvedModel m = baker.getModel(id);
            var textures = m.getTopTextureSlots();
            List<BakedQuad> quads = m.bakeTopGeometry(textures, baker, BlockModelRotation.X0_Y0).getAll();
            Vector3f[] extents = BlockModelWrapper.computeExtents(quads);
            return new Baked(quads, ModelRenderProperties.fromResolvedModel(baker, m, textures), () -> extents);
        }
    }

    private void layer(ItemStackRenderState state, Baked model, ItemDisplayContext ctx, net.minecraft.client.renderer.RenderType type) {
        var layer = state.newLayer();
        layer.prepareTintLayers(1)[0] = 0xFF000000 | this.tint;
        layer.setRenderType(type);
        model.look.applyToLayer(layer, ctx);
        layer.setExtents(model.extents);
        layer.prepareQuadList().addAll(model.quads);
    }

    public record Unbaked(List<ResourceLocation> cutout, List<ResourceLocation> translucent, int tint) implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                ResourceLocation.CODEC.listOf().fieldOf("cutout").forGetter(Unbaked::cutout),
                ResourceLocation.CODEC.listOf().fieldOf("translucent").forGetter(Unbaked::translucent),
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
        public ItemModel bake(BakingContext context) {
            return new LayeredItemModel(this.cutout.stream().map(id -> Baked.of(context.blockModelBaker(), id)).toList(), this.translucent.stream().map(id -> Baked.of(context.blockModelBaker(), id)).toList(), this.tint);
        }
    }
}
