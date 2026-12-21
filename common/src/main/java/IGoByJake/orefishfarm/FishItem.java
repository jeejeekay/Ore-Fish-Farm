package IGoByJake.orefishfarm;

import IGoByJake.orefishfarm.data.FishData;
import IGoByJake.orefishfarm.data.FishGenes;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * The mod's own fish items. One caught without a matching bucket is alive (it has stats and genes, shown in its
 * tooltip); clicking a matching bucket of liquid onto it in an inventory puts it in a Fish Bucket.
 */
public class FishItem extends Item {
    public FishItem(Properties props) {
        super(props);
    }

    /** A live fish: one with stats, not one that came from a furnace, a chest or a recipe. */
    public static boolean isLive(ItemStack stack) {
        return stack.getItem() instanceof FishItem && FishGenes.has(stack);
    }

    /** The habitat whose bucket can pick this fish up, or null. */
    @Nullable
    private static ResourceLocation homeFor(ItemStack fish, ItemStack bucket) {
        FishData.Fish f = FishData.fish(fish);
        if (f == null || bucket.isEmpty()) return null;
        for (ResourceLocation h : FishData.habitats(f)) if (bucket.is(FishData.habitat(h).bucket())) return h;
        return null;
    }

    /** The Fish Bucket a live fish and a bucket of its liquid make: one fish, with its stats and genes. */
    private static ItemStack bucketUp(ItemStack fish, ResourceLocation home) {
        ItemStack out = FishData.bucketOf(FishData.fish(fish));
        FishGenes.copyData(fish, out);
        FishBucketItem.setHabitat(out, home);
        return out;
    }

    /** A bucket of liquid clicked onto a live fish. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack fish, ItemStack carried, Slot slot, ClickAction action, Player player, SlotAccess access) {
        if (action != ClickAction.PRIMARY || !isLive(fish) || carried.getCount() != 1 || !slot.allowModification(player)) return false;
        ResourceLocation home = homeFor(fish, carried);
        if (home == null) return false;
        access.set(bucketUp(fish, home));
        fish.shrink(1);
        slot.setChanged();
        player.playSound(SoundEvents.BUCKET_FILL_FISH, 1.0F, 1.0F);
        return true;
    }

    /** A live fish clicked onto a bucket of liquid. */
    @Override
    public boolean overrideStackedOnOther(ItemStack fish, Slot slot, ClickAction action, Player player) {
        ItemStack bucket = slot.getItem();
        if (action != ClickAction.PRIMARY || !isLive(fish) || bucket.getCount() != 1 || !slot.allowModification(player)) return false;
        ResourceLocation home = homeFor(fish, bucket);
        if (home == null || !slot.mayPlace(FishData.bucketOf(FishData.fish(fish)))) return false;
        slot.set(bucketUp(fish, home));
        fish.shrink(1);
        player.playSound(SoundEvents.BUCKET_FILL_FISH, 1.0F, 1.0F);
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tips, TooltipFlag flag) {
        if (isLive(stack)) tips.add(Component.translatable("tooltip.orefishfarm.live_fish").withStyle(ChatFormatting.GRAY));
    }

    /** Fish that run a Power Tank. Tags reach the client, so any mod's fish added here gets the ⚡ tooltip too. */
    public static final TagKey<Item> POWER_FISH = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, new ResourceLocation(OreFishFarm.MODID, "power_fish"));
    public static final TagKey<Item> HYBRID_FISH = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, new ResourceLocation(OreFishFarm.MODID, "hybrid_fish"));
}
