package IGoByJake.orefishfarm.fabric.mixin;

import IGoByJake.orefishfarm.fishing.FishingEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A bobber cast from a rod with lava or void tackle is swapped for this mod's bobber (Forge: EntityJoinLevelEvent). */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @Inject(method = "addFreshEntity", at = @At("HEAD"), cancellable = true)
    private void orefishfarm$swapBobber(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        var hook = FishingEvents.replaceHook(entity);
        if (hook != null) cir.setReturnValue(((ServerLevel) (Object) this).addFreshEntity(hook));
    }

    /** A fish caught alive flies to the angler as the mob, not the item (Forge: EntityJoinLevelEvent). */
    @Inject(method = "addFreshEntity", at = @At("HEAD"), cancellable = true)
    private void orefishfarm$liveCatch(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (IGoByJake.orefishfarm.fishing.LiveCatch.replaceItem(entity)) cir.setReturnValue(true);
    }
}
