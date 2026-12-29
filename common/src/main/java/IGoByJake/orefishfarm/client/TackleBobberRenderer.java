package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.tackle.Tackle;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;

/**
 * Vanilla's bobber, except when the rod's tackle is in {@code #orefishfarm:custom_bobber}: then the bobber is drawn
 * with {@code <ns>:textures/entity/bobber/<path>.png}. Vanilla does all the drawing (bobber and line); only the
 * bobber's texture is swapped.
 */
public class TackleBobberRenderer extends FishingHookRenderer {
    private static final RenderType VANILLA = RenderTypes.entityCutout(Identifier.withDefaultNamespace("textures/entity/fishing_hook.png"));

    public TackleBobberRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    /** Vanilla's, plus the tackle's own bobber picture (null = vanilla's). */
    private static class State extends net.minecraft.client.renderer.entity.state.FishingHookRenderState {
        Identifier bobber;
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
    public void submit(net.minecraft.client.renderer.entity.state.FishingHookRenderState state, PoseStack pose, SubmitNodeCollector out, net.minecraft.client.renderer.state.level.CameraRenderState camera) {
        super.submit(state, pose, state instanceof State s && s.bobber != null ? swapped(out, RenderTypes.entityCutout(s.bobber)) : out, camera);
    }

    /** {@code out}, with whatever is drawn with vanilla's bobber picture drawn with {@code own} instead. */
    private static SubmitNodeCollector swapped(SubmitNodeCollector out, RenderType own) {
        return (SubmitNodeCollector) java.lang.reflect.Proxy.newProxyInstance(SubmitNodeCollector.class.getClassLoader(), new Class<?>[]{SubmitNodeCollector.class}, (self, method, args) -> {
            if (args != null) for (int i = 0; i < args.length; i++) if (args[i] == VANILLA) args[i] = own;
            try {
                return method.invoke(out, args);
            } catch (java.lang.reflect.InvocationTargetException e) {
                throw e.getCause();
            }
        });
    }

    private static Identifier texture(FishingHook hook) {
        Player player = hook.getPlayerOwner();
        if (player == null) return null;
        ItemStack tackle = Tackle.get(Tackle.rodOf(player));
        if (tackle.isEmpty() || !tackle.is(Tackle.CUSTOM_BOBBER)) return null;
        Identifier id = BuiltInRegistries.ITEM.getKey(tackle.getItem());
        return Identifier.fromNamespaceAndPath(id.getNamespace(), "textures/entity/bobber/" + id.getPath() + ".png");
    }
}
