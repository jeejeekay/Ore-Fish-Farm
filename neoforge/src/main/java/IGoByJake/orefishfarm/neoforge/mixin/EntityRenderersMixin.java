package IGoByJake.orefishfarm.neoforge.mixin;

import IGoByJake.orefishfarm.client.TackleBobberRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

/** Vanilla's bobber shows the rod's tackle: its renderer is swapped for this mod's (since 26.4 a mob's renderer can only be registered once). */
@Mixin(EntityRenderers.class)
public abstract class EntityRenderersMixin {
    @Inject(method = "createEntityRenderers", at = @At("RETURN"), cancellable = true)
    private static void orefishfarm$bobber(EntityRendererProvider.Context context, CallbackInfoReturnable<Map<EntityType<?>, EntityRenderer<?, ?>>> cir) {
        Map<EntityType<?>, EntityRenderer<?, ?>> all = new HashMap<>(cir.getReturnValue());
        all.put(EntityTypes.FISHING_BOBBER, new TackleBobberRenderer(context));
        cir.setReturnValue(all);
    }
}
