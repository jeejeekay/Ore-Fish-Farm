package IGoByJake.orefishfarm.fabric.mixin;

import IGoByJake.orefishfarm.tackle.TackleEvents;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A vanilla bobber's catch wears the rod's tackle (Forge: ItemFishedEvent). */
@Mixin(FishingHook.class)
public abstract class FishingHookMixin {
    @Inject(method = "retrieve", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;",
            shift = At.Shift.AFTER))
    private void orefishfarm$fished(ItemStack rod, CallbackInfoReturnable<Integer> cir) {
        TackleEvents.fished((FishingHook) (Object) this);
    }
}
