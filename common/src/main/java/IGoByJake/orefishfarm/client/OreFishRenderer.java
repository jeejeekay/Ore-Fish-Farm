package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.entity.OreFish;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

/**
 * Living ore fish: the same side-view model the tanks use, turned to face where it swims, tail wagging.
 *
 * <p>A fish that isn't in a world (a picture of one: Patchouli's entity pages, other screens that show a mob) is
 * never ticked or in water, so it is drawn upright and swimming, wagging by the clock, with both sides of every face
 * (see {@link FishRender#render(net.minecraft.world.item.ItemStack, String, PoseStack, Brush, int, float, boolean)}).
 */
public class OreFishRenderer extends EntityRenderer<OreFish, OreFishRenderer.State> {
    private static final float SCALE = 0.55F;

    public OreFishRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.2F;
    }

    /** Half the drawn length of this fish's model, in blocks at the mob's own size. */
    static float halfLength(OreFish fish) {
        return FishRender.length(fish.fishItem()) * SCALE * fish.sizeScale() / 2;
    }

    /** Everything about one fish that its drawing needs, taken from the mob once a frame. */
    public static class State extends net.minecraft.client.renderer.entity.state.EntityRenderState {
        net.minecraft.world.item.ItemStack fish = net.minecraft.world.item.ItemStack.EMPTY;
        String variant = "";
        float big, height, yaw, climb, halfLength, wag;
        boolean crawls, wet, shown, cull;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(OreFish fish, State s, float partial) {
        super.extractRenderState(fish, s, partial);
        s.fish = fish.fishItem();
        s.shown = fish.level().getEntity(fish.getId()) != fish; // a picture of a fish, not one in the world
        s.cull = !s.shown || FishLook.inWorld; // both sides of a flat fin drawn at once flicker
        float age = s.shown ? (net.minecraft.util.Util.getMillis() % 1_000_000L) / 50F : fish.tickCount + partial;
        s.crawls = fish.crawls();
        s.wet = s.shown || s.crawls || fish.swimming(); // a snail never lies on its side
        s.big = SCALE * fish.sizeScale();
        s.height = fish.getBbHeight();
        s.variant = fish instanceof IGoByJake.orefishfarm.entity.DataFish df && df.isSheared() ? "_sheared" : "";
        s.yaw = Mth.rotLerp(partial, fish.yBodyRotO, fish.yBodyRot);
        s.climb = s.crawls ? fish.climbTilt(partial) : 0;
        s.halfLength = halfLength(fish);
        s.wag = s.crawls ? Mth.sin(age * 0.05F) * 4F : Mth.sin(age * (s.wet ? 0.6F : 1.4F)) * (s.wet ? 18F : 28F);
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        pose.pushPose();
        // Lifted so the model fills its hitbox and never pokes below it (into the ground or a tank's floor).
        pose.translate(0, s.crawls ? FishRender.stand(s.fish, s.big) : FishRender.lift(s.fish, s.variant, s.big, s.height), 0);
        // Entity yaw 0 faces +z; the model's head is +x, so turn it a quarter.
        pose.mulPose(Axis.YP.rotationDegrees(-s.yaw - 90F));
        if (s.climb > 0) { // up a wall: nose up, its foot against the wall
            float foot = FishRender.stand(s.fish, s.big);
            pose.translate(s.climb * s.boundingBoxWidth / 2, s.climb * s.halfLength - foot, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(90F * s.climb));
            pose.translate(0, foot, 0);
        }
        if (!s.wet) {
            pose.translate(0, -0.05F, 0);
            pose.mulPose(Axis.XP.rotationDegrees(90)); // flopping on its side
        }
        pose.scale(s.big, s.big, s.big);
        FishRender.render(s.fish, s.variant, pose, new Brush(out, camera), s.lightCoords, s.wag, s.cull);
        pose.popPose();
        super.submit(s, pose, out, camera);
    }
}
