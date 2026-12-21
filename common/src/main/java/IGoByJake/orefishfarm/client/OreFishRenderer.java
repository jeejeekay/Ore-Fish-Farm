package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.entity.OreFish;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Living ore fish: the same side-view model the tanks use, turned to face where it swims, tail wagging.
 *
 * <p>A fish that isn't in a world (a picture of one: Patchouli's entity pages, other screens that show a mob) is
 * never ticked or in water, so it is drawn upright and swimming, wagging by the clock, with both sides of every face
 * (see {@link FishRender#render(net.minecraft.world.item.ItemStack, String, PoseStack, MultiBufferSource, int, float, boolean)}).
 */
public class OreFishRenderer extends EntityRenderer<OreFish> {
    private static final float SCALE = 0.55F;

    public OreFishRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.2F;
    }

    @Override
    public void render(OreFish fish, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        boolean shown = fish.level().getEntity(fish.getId()) != fish; // a picture of a fish, not one in the world
        float age = shown ? (net.minecraft.Util.getMillis() % 1_000_000L) / 50F : fish.tickCount + partial;
        boolean wet = shown || fish.swimming();
        float big = SCALE * fish.sizeScale();
        String variant = fish instanceof IGoByJake.orefishfarm.entity.DataFish df && df.isSheared() ? "_sheared" : "";
        pose.pushPose();
        // Lifted so the model fills its hitbox and never pokes below it (into the ground or a tank's floor).
        pose.translate(0, FishRender.lift(fish.fishItem(), variant, big, fish.getBbHeight()), 0);
        // Entity yaw 0 faces +z; the model's head is +x, so turn it a quarter.
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, fish.yBodyRotO, fish.yBodyRot) - 90F));
        if (!wet) {
            pose.translate(0, -0.05F, 0);
            pose.mulPose(Axis.XP.rotationDegrees(90)); // flopping on its side
        }
        pose.scale(big, big, big);
        float wag = Mth.sin(age * (wet ? 0.6F : 1.4F)) * (wet ? 18F : 28F);
        FishRender.render(fish.fishItem(), variant, pose, buffers, light, wag, !shown);
        pose.popPose();
        super.render(fish, yaw, partial, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(OreFish fish) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
