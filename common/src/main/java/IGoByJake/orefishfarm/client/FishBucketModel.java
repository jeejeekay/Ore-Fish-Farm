package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.FishBucketItem;
import IGoByJake.orefishfarm.data.FishData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.MissingItemModel;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Item model type {@code orefishfarm:fish_bucket}, the Fish Bucket's look. A species with its own bucket picture
 * ({@code <ns>:items/fish_bucket/<fish>.json}, like vanilla's bucket of cod: the fish lying across the top of a
 * bucket) shows that; in the bucket of another habitat it can live in, it shows that habitat's bucket with the fish
 * part ({@code <ns>:items/fish_bucket_fish/<fish>.json}) on top. Any other species (fish added by datapacks or other
 * mods without one) shows its habitat's bucket with the fish's sprite in front of it.
 */
public record FishBucketModel(ModelRenderProperties flat) implements ItemModel {
    @Nullable
    private static ItemModel picture(String folder, ResourceLocation fish) {
        ItemModel m = Minecraft.getInstance().getModelManager().getItemModel(ResourceLocation.fromNamespaceAndPath(fish.getNamespace(), folder + "/" + fish.getPath()));
        return m == null || m instanceof MissingItemModel ? null : m;
    }

    @Override
    public void update(ItemStackRenderState state, ItemStack stack, ItemModelResolver resolver, ItemDisplayContext ctx, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
        ItemStack species = FishData.display(stack);
        Item vanilla = species.isEmpty() ? null : FishData.vanillaBucket(species.getItem());
        if (vanilla != null) {
            // An older Fish Bucket of a fish that has its own bucket (cod, salmon): draw that bucket.
            resolver.appendItemLayers(state, new ItemStack(vanilla), ctx, level, entity, seed);
            return;
        }
        if (!species.isEmpty()) {
            ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(species.getItem());
            FishData.Fish known = FishData.fish(stack);
            // In another habitat's bucket (an Obsidmarlin in a lava bucket): that bucket, with just the fish on top.
            if (known != null && !FishData.bucketHabitat(stack).equals(known.habitat())) {
                ItemModel part = picture("fish_bucket_fish", id);
                if (part != null) {
                    resolver.appendItemLayers(state, FishBucketItem.look(stack), ctx, level, entity, seed);
                    part.update(state, stack, resolver, ctx, level, entity, seed);
                    return;
                }
            }
            ItemModel own = picture("fish_bucket", id);
            if (own != null) {
                own.update(state, stack, resolver, ctx, level, entity, seed);
                return;
            }
        }
        resolver.appendItemLayers(state, FishBucketItem.look(stack), ctx, level, entity, seed);
        if (!species.isEmpty() && species.getItem() != stack.getItem()) {
            var layer = state.newLayer();
            state.appendModelIdentityElement(species.getItem());
            state.setAnimated();
            layer.setupSpecialModel(InFront.INSTANCE, species);
            this.flat.applyToLayer(layer, ctx);
        }
    }

    /** The fish's own sprite, small, in front of the bucket. */
    private static final class InFront implements SpecialModelRenderer<ItemStack> {
        static final InFront INSTANCE = new InFront();

        /** The space it may take up, for screens. */
        @Override
        public void getExtents(java.util.Set<org.joml.Vector3f> out) {
            for (int i = 0; i < 8; i++) out.add(new org.joml.Vector3f(i & 1, i >> 1 & 1, i >> 2 & 1));
        }

        @Override
        public ItemStack extractArgument(ItemStack stack) {
            return stack;
        }

        @Override
        public void render(@Nullable ItemStack fish, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay, boolean foil) {
            if (fish == null) return;
            pose.pushPose();
            pose.translate(0.64, 0.38, 0.54);
            pose.scale(0.62F, 0.62F, 0.62F);
            Minecraft.getInstance().getItemRenderer().renderStatic(fish, ItemDisplayContext.NONE, light, overlay, pose, buffers, null, 0);
            pose.popPose();
        }
    }

    public record Unbaked() implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> CODEC = MapCodec.unit(new Unbaked());
        private static final ResourceLocation FLAT = ResourceLocation.withDefaultNamespace("item/water_bucket");

        @Override
        public MapCodec<Unbaked> type() {
            return CODEC;
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            resolver.markDependency(FLAT);
        }

        @Override
        public ItemModel bake(BakingContext context) {
            var baker = context.blockModelBaker();
            var model = baker.getModel(FLAT);
            return new FishBucketModel(ModelRenderProperties.fromResolvedModel(baker, model, model.getTopTextureSlots()));
        }
    }
}
