package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.tackle.Tackle;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;

/**
 * Vanilla's bobber, except when the rod's tackle is in {@code #orefishfarm:custom_bobber}: then the bobber is drawn
 * with {@code <ns>:textures/entity/bobber/<path>.png}. Vanilla does all the drawing (bobber and line); only the
 * bobber's texture is swapped.
 */
public class TackleBobberRenderer extends FishingHookRenderer {
    private static final RenderType VANILLA = RenderType.entityCutout(ResourceLocation.withDefaultNamespace("textures/entity/fishing_hook.png"));

    public TackleBobberRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    /** Vanilla's, plus the tackle's own bobber picture (null = vanilla's). */
    private static class State extends net.minecraft.client.renderer.entity.state.FishingHookRenderState {
        ResourceLocation bobber;
    }

    @Override
    public net.minecraft.client.renderer.entity.state.FishingHookRenderState createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(FishingHook hook, net.minecraft.client.renderer.entity.state.FishingHookRenderState state, float partial) {
        super.extractRenderState(hook, state, partial);
        if (state instanceof State s) s.bobber = texture(hook);
    }

    @Override
    public void render(net.minecraft.client.renderer.entity.state.FishingHookRenderState state, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!(state instanceof State s) || s.bobber == null) {
            super.render(state, pose, buffers, light);
            return;
        }
        RenderType own = RenderType.entityCutout(s.bobber);
        super.render(state, pose, type -> buffers.getBuffer(type == VANILLA ? own : type), light);
    }

    private static ResourceLocation texture(FishingHook hook) {
        Player player = hook.getPlayerOwner();
        if (player == null) return null;
        ItemStack tackle = Tackle.get(Tackle.rodOf(player));
        if (tackle.isEmpty() || !tackle.is(Tackle.CUSTOM_BOBBER)) return null;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(tackle.getItem());
        return ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "textures/entity/bobber/" + id.getPath() + ".png");
    }
}
