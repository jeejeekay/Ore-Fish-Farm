package IGoByJake.orefishfarm.platform.items;

import net.minecraft.world.item.ItemStack;

public final class ItemHandlerHelper {
    private ItemHandlerHelper() {}

    /** Same item and tag, and stackable. */
    public static boolean canItemStacksStack(ItemStack a, ItemStack b) {
        return !a.isEmpty() && !b.isEmpty() && a.isStackable() && ItemStack.isSameItemSameComponents(a, b);
    }

    /** Puts the stack in: first onto matching stacks, then into empty slots. Returns what is left. */
    public static ItemStack insertItemStacked(IItemHandler h, ItemStack stack, boolean simulate) {
        if (h == null || stack.isEmpty()) return stack;
        if (!stack.isStackable()) {
            for (int i = 0; i < h.getSlots() && !stack.isEmpty(); i++) stack = h.insertItem(i, stack, simulate);
            return stack;
        }
        for (int i = 0; i < h.getSlots() && !stack.isEmpty(); i++) {
            if (canItemStacksStack(h.getStackInSlot(i), stack)) stack = h.insertItem(i, stack, simulate);
        }
        for (int i = 0; i < h.getSlots() && !stack.isEmpty(); i++) {
            if (h.getStackInSlot(i).isEmpty()) stack = h.insertItem(i, stack, simulate);
        }
        return stack;
    }
}
