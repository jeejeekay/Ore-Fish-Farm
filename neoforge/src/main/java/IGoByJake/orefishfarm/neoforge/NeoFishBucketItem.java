package IGoByJake.orefishfarm.neoforge;

import IGoByJake.orefishfarm.FishBucketItem;
import net.minecraft.world.item.ItemStack;


/** The Fish Bucket on NeoForge: drawn by its own renderer, and crafting leaves the empty bucket of its habitat. */
public class NeoFishBucketItem extends FishBucketItem {
    public NeoFishBucketItem(Properties props) {
        super(props);
    }

    @Override
    public @org.jetbrains.annotations.Nullable net.minecraft.world.item.ItemStackTemplate getCraftingRemainder(net.minecraft.world.item.ItemInstance stack) {
        ItemStack left = craftingRemainder(stack instanceof ItemStack s ? s : new ItemStack(this));
        return left.isEmpty() ? null : net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(left);
    }
}
