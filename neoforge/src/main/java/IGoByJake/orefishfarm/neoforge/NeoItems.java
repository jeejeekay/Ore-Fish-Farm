package IGoByJake.orefishfarm.neoforge;

import IGoByJake.orefishfarm.platform.items.IItemHandler;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/** Turns Forge's item handlers into this mod's and back (the methods are the same). */
final class NeoItems {
    private NeoItems() {}

    /** Another mod's inventory, for the shared code. */
    static IItemHandler wrap(net.neoforged.neoforge.items.IItemHandler h) {
        if (h instanceof Exposed e) return e.inner;
        return new Wrapped(h);
    }

    /** This mod's inventory, for Forge's capability. */
    static net.neoforged.neoforge.items.IItemHandler expose(IItemHandler h) {
        if (h instanceof Wrapped w) return w.inner;
        return new Exposed(h);
    }

    private record Wrapped(net.neoforged.neoforge.items.IItemHandler inner) implements IItemHandler {
        @Override public int getSlots() { return this.inner.getSlots(); }
        @Override public ItemStack getStackInSlot(int slot) { return this.inner.getStackInSlot(slot); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return this.inner.insertItem(slot, stack, simulate); }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return this.inner.extractItem(slot, amount, simulate); }
        @Override public int getSlotLimit(int slot) { return this.inner.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return this.inner.isItemValid(slot, stack); }
    }

    private record Exposed(IItemHandler inner) implements net.neoforged.neoforge.items.IItemHandler {
        @Override public int getSlots() { return this.inner.getSlots(); }
        @Override public @NotNull ItemStack getStackInSlot(int slot) { return this.inner.getStackInSlot(slot); }
        @Override public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) { return this.inner.insertItem(slot, stack, simulate); }
        @Override public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) { return this.inner.extractItem(slot, amount, simulate); }
        @Override public int getSlotLimit(int slot) { return this.inner.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) { return this.inner.isItemValid(slot, stack); }
    }
}
