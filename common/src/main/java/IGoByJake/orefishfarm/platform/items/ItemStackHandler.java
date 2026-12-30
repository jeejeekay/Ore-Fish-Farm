package IGoByJake.orefishfarm.platform.items;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * A plain list of slots. Saved as {"Items": [{Slot, item...}], "Size": n}, the same layout Forge's item handler
 * used, so tanks saved before the split load unchanged.
 */
public class ItemStackHandler implements IItemHandlerModifiable {
    protected NonNullList<ItemStack> stacks;

    public ItemStackHandler(int size) {
        this.stacks = NonNullList.withSize(size, ItemStack.EMPTY);
    }

    public void setSize(int size) {
        this.stacks = NonNullList.withSize(size, ItemStack.EMPTY);
    }

    @Override
    public int getSlots() {
        return this.stacks.size();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return this.stacks.get(slot);
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        this.stacks.set(slot, stack);
        onContentsChanged(slot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        if (!isItemValid(slot, stack)) return stack;
        ItemStack here = this.stacks.get(slot);
        int room = Math.min(getSlotLimit(slot), stack.getMaxStackSize());
        if (!here.isEmpty()) {
            if (!ItemHandlerHelper.canItemStacksStack(stack, here)) return stack;
            room -= here.getCount();
        }
        if (room <= 0) return stack;
        int moved = Math.min(room, stack.getCount());
        if (!simulate) {
            if (here.isEmpty()) this.stacks.set(slot, stack.copyWithCount(moved));
            else here.grow(moved);
            onContentsChanged(slot);
        }
        return moved == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - moved);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount <= 0) return ItemStack.EMPTY;
        ItemStack here = this.stacks.get(slot);
        if (here.isEmpty()) return ItemStack.EMPTY;
        int taken = Math.min(amount, Math.min(here.getCount(), here.getMaxStackSize()));
        ItemStack out = here.copyWithCount(taken);
        if (!simulate) {
            this.stacks.set(slot, taken == here.getCount() ? ItemStack.EMPTY : here.copyWithCount(here.getCount() - taken));
            onContentsChanged(slot);
        }
        return out;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return true;
    }

    public CompoundTag serializeNBT(net.minecraft.core.HolderGetter.Provider regs) {
        ListTag items = new ListTag();
        for (int i = 0; i < this.stacks.size(); i++) {
            if (this.stacks.get(i).isEmpty()) continue;
            CompoundTag t = new CompoundTag();
            t.putInt("Slot", i);
            t.merge(IGoByJake.orefishfarm.data.StackData.save(this.stacks.get(i), regs));
            items.add(t); // the slot number and the stack, in a new tag
        }
        CompoundTag nbt = new CompoundTag();
        nbt.put("Items", items);
        nbt.putInt("Size", this.stacks.size());
        return nbt;
    }

    public void deserializeNBT(net.minecraft.core.HolderGetter.Provider regs, CompoundTag nbt) {
        setSize(nbt.contains("Size") ? nbt.getIntOr("Size", 0) : this.stacks.size());
        ListTag items = nbt.getListOrEmpty("Items");
        for (int i = 0; i < items.size(); i++) {
            CompoundTag t = items.getCompoundOrEmpty(i);
            int slot = t.getIntOr("Slot", 0);
            if (slot >= 0 && slot < this.stacks.size()) this.stacks.set(slot, IGoByJake.orefishfarm.data.StackData.load(t, regs));
        }
        onLoad();
    }

    protected void onLoad() {
    }

    protected void onContentsChanged(int slot) {
    }
}
