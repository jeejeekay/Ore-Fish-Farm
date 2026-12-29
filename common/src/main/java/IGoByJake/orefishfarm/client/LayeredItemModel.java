package IGoByJake.orefishfarm.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Item model type {@code orefishfarm:layers}: models drawn cut out, then models drawn translucent over them, with one
 * colour for everything tinted. The tanks' items: frame, sand and plants first, then water and glass (all of it on
 * one translucent layer drew parts in the wrong order).
 */
public record LayeredItemModel(List<BakedModel> cutout, List<BakedModel> translucent, int tint) implements ItemModel {
    @Override
    public void update(ItemStackRenderState state, ItemStack stack, ItemModelResolver resolver, ItemDisplayContext ctx, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
        for (BakedModel m : this.cutout) layer(state, m, Sheets.cutoutBlockSheet());
        for (BakedModel m : this.translucent) layer(state, m, Sheets.translucentItemSheet());
    }

    private void layer(ItemStackRenderState state, BakedModel model, net.minecraft.client.renderer.RenderType type) {
        var layer = state.newLayer();
        layer.prepareTintLayers(1)[0] = 0xFF000000 | this.tint;
        layer.setupBlockModel(model, type);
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
            this.cutout.forEach(resolver::resolve);
            this.translucent.forEach(resolver::resolve);
        }

        @Override
        public ItemModel bake(BakingContext context) {
            return new LayeredItemModel(this.cutout.stream().map(context::bake).toList(), this.translucent.stream().map(context::bake).toList(), this.tint);
        }
    }
}
