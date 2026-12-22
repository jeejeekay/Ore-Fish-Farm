package IGoByJake.orefishfarm.neoforge;

import IGoByJake.orefishfarm.FishBucketItem;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

/** The Fish Bucket on NeoForge: drawn by its own renderer, and crafting leaves the empty bucket of its habitat. */
public class NeoFishBucketItem extends FishBucketItem {
    public NeoFishBucketItem(Properties props) {
        super(props);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return IGoByJake.orefishfarm.client.FishBucketRenderer.get();
            }
        });
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return craftingRemainder(stack);
    }
}
