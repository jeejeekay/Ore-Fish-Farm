package IGoByJake.orefishfarm.platform.items;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A menu slot backed by an {@link IItemHandler} slot (the vanilla container behind it is an empty stand-in). */
public class SlotItemHandler extends Slot {
    private static final Container EMPTY = new SimpleContainer(0);
    private final IItemHandler handler;
    private final int index;

    public SlotItemHandler(IItemHandler handler, int index, int x, int y) {
        super(EMPTY, index, x, y);
        this.handler = handler;
        this.index = index;
    }

    public IItemHandler getItemHandler() {
        return this.handler;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return !stack.isEmpty() && this.handler.isItemValid(this.index, stack);
    }

    @Override
    public ItemStack getItem() {
        return this.handler.getStackInSlot(this.index);
    }

    @Override
    public void set(ItemStack stack) {
        ((IItemHandlerModifiable) this.handler).setStackInSlot(this.index, stack);
        setChanged();
    }

    @Override
    public void initialize(ItemStack stack) {
        ((IItemHandlerModifiable) this.handler).setStackInSlot(this.index, stack);
        setChanged();
    }

    @Override
    public void onQuickCraft(ItemStack a, ItemStack b) {
    }

    @Override
    public int getMaxStackSize() {
        return this.handler.getSlotLimit(this.index);
    }

    /** How many of this item the slot can hold, asking the handler (so its own limits count). */
    @Override
    public int getMaxStackSize(ItemStack stack) {
        ItemStack full = stack.copyWithCount(stack.getMaxStackSize());
        ItemStack here = this.handler.getStackInSlot(this.index);
        if (this.handler instanceof IItemHandlerModifiable m) {
            m.setStackInSlot(this.index, ItemStack.EMPTY);
            ItemStack rest = this.handler.insertItem(this.index, full, true);
            m.setStackInSlot(this.index, here);
            return full.getCount() - rest.getCount();
        }
        ItemStack rest = this.handler.insertItem(this.index, full, true);
        return here.getCount() + full.getCount() - rest.getCount();
    }

    @Override
    public boolean mayPickup(Player player) {
        return !this.handler.extractItem(this.index, 1, true).isEmpty();
    }

    @Override
    public ItemStack remove(int amount) {
        return this.handler.extractItem(this.index, amount, false);
    }
}
