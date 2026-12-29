package IGoByJake.orefishfarm.fabric;

import IGoByJake.orefishfarm.FishBucketItem;
import net.minecraft.world.item.ItemStack;

/** The Fish Bucket on Fabric: crafting leaves the empty bucket of its habitat (its look: see the client entry point). */
public class FabricFishBucketItem extends FishBucketItem {
    public FabricFishBucketItem(Properties props) {
        super(props);
    }

    @Override
    public @org.jetbrains.annotations.Nullable net.minecraft.world.item.ItemStackTemplate getCraftingRemainder(ItemStack stack) {
        ItemStack left = craftingRemainder(stack);
        return left.isEmpty() ? null : net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(left);
    }
}
