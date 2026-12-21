package IGoByJake.orefishfarm.fabric;

import IGoByJake.orefishfarm.FishBucketItem;
import net.minecraft.world.item.ItemStack;

/** The Fish Bucket on Fabric: crafting leaves the empty bucket of its habitat (its look: see the client entry point). */
public class FabricFishBucketItem extends FishBucketItem {
    public FabricFishBucketItem(Properties props) {
        super(props);
    }

    @Override
    public ItemStack getRecipeRemainder(ItemStack stack) {
        return craftingRemainder(stack);
    }
}
