package IGoByJake.orefishfarm.fabric.mixin;

import IGoByJake.orefishfarm.voidliquid.VoidLiquid;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Living things in void liquid take the void's damage (Forge: LivingTickEvent). */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void orefishfarm$voidLiquid(CallbackInfo ci) {
        VoidLiquid.livingTick((LivingEntity) (Object) this);
    }
}
