package IGoByJake.orefishfarm.neoforge;

import IGoByJake.orefishfarm.FishBucketItem;
import net.minecraft.world.item.ItemStack;


/** The Fish Bucket on NeoForge: drawn by its own renderer, and crafting leaves the empty bucket of its habitat. */
public class NeoFishBucketItem extends FishBucketItem {
    public NeoFishBucketItem(Properties props) {
        super(props);
    }

    @Override
    public ItemStack getCraftingRemainder(ItemStack stack) {
        return craftingRemainder(stack);
    }
}
