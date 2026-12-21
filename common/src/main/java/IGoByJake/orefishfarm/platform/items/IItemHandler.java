package IGoByJake.orefishfarm.platform.items;

import net.minecraft.world.item.ItemStack;

/**
 * An inventory by slot, with simulated inserts and extracts: what the tanks, pipes and menus use. The same shape as
 * Forge's item handler, so each loader can turn other blocks' inventories into one (and this mod's into theirs).
 */
public interface IItemHandler {
    int getSlots();

    ItemStack getStackInSlot(int slot);

    /** Puts what fits into the slot; returns what is left. With simulate, nothing changes. */
    ItemStack insertItem(int slot, ItemStack stack, boolean simulate);

    /** Takes up to {@code amount} out of the slot; with simulate, nothing changes. */
    ItemStack extractItem(int slot, int amount, boolean simulate);

    int getSlotLimit(int slot);

    boolean isItemValid(int slot, ItemStack stack);
}
