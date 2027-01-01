package IGoByJake.orefishfarm.menu;

import IGoByJake.orefishfarm.FishBucketItem;
import IGoByJake.orefishfarm.data.FishData;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/**
 * Hands in the water, for the fish slots of the tank and pipe screens. A bucket of fish clicked on an empty slot lets
 * the fish in and stays in the hand as its water (lava, void) bucket. That bucket clicked on a fish takes it out alive.
 * Taken any other way (click, shift-click, number key, drop) a fish is a plain fish item, with nothing of the live one.
 */
public final class FishHands {
    private FishHands() {}

    /** Runs a click on a fish slot and looks at what it did. */
    public interface Watcher {
        void click(Slot slot, ItemStack carried, ContainerInput type, Runnable click);
    }

    /** Handles a click on a fish slot; false = an ordinary click. {@code takes}: whether the slot takes this bucket. */
    public static boolean clicked(AbstractContainerMenu menu, Slot slot, int button, ContainerInput type, Player player, Predicate<ItemStack> takes) {
        ItemStack fish = slot.getItem(), carried = menu.getCarried();
        boolean live = FishData.isLive(fish);
        switch (type) {
            case PICKUP -> {
                if (fish.isEmpty()) {
                    if (!FishData.isFish(carried)) return false;
                    if (takes.test(carried)) {
                        ItemStack left = FishData.bucketLeft(carried);
                        slot.set(FishData.loose(carried));
                        if (carried.getCount() == 1) menu.setCarried(left);
                        else {
                            carried.shrink(1);
                            if (!left.isEmpty()) give(player, left);
                        }
                    }
                    return true;
                }
                Identifier into = live ? FishData.scoopHabitat(fish, carried) : null;
                if (into == null) return !carried.isEmpty(); // nothing to swap with a fish
                ItemStack out = FishData.scooped(fish);
                FishBucketItem.setHabitat(out, into);
                slot.set(ItemStack.EMPTY);
                if (carried.getCount() == 1) menu.setCarried(out);
                else {
                    carried.shrink(1);
                    give(player, out);
                }
                return true;
            }
            case SWAP -> {
                if (!(button >= 0 && button < 9 || button == 40)) return true;
                ItemStack there = player.getInventory().getItem(button);
                if (there.isEmpty()) {
                    if (!fish.isEmpty()) player.getInventory().setItem(button, slot.remove(1));
                } else if (fish.isEmpty() && there.getCount() == 1 && FishData.isFish(there) && takes.test(there)) {
                    ItemStack left = FishData.bucketLeft(there);
                    slot.set(FishData.loose(there));
                    player.getInventory().setItem(button, left);
                }
                return true;
            }
            case CLONE -> {
                if (!live) return false;
                if (player.getAbilities().instabuild && carried.isEmpty()) menu.setCarried(FishData.deadItem(fish));
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** What a fish is when it leaves its slot by hand. */
    public static ItemStack taken(ItemStack fish) {
        return FishData.isLive(fish) ? FishData.deadItem(fish) : fish;
    }

    private static void give(Player player, ItemStack s) {
        if (!player.getInventory().add(s)) player.drop(s, false, net.minecraft.util.Prediction.SERVER_ONLY);
    }
}
