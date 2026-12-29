package IGoByJake.orefishfarm.fabric.mixin;

import IGoByJake.orefishfarm.fabric.FabricLoot;
import IGoByJake.orefishfarm.loot.FishingLoot;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The fishing changes (fish in ordinary fishing, tackle, live catches) run on every rolled table's loot, where
 * Forge runs its global loot modifiers.
 */
@Mixin(LootTable.class)
public abstract class LootTableMixin {
    @Inject(method = "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootContext;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;",
            at = @At("RETURN"), cancellable = true)
    private void orefishfarm$fishing(LootContext context, CallbackInfoReturnable<ObjectArrayList<ItemStack>> cir) {
        cir.setReturnValue(FishingLoot.all(FabricLoot.idOf((LootTable) (Object) this), cir.getReturnValue(), context));
    }
}
