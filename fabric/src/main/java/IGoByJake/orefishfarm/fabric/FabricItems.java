package IGoByJake.orefishfarm.fabric;

import IGoByJake.orefishfarm.platform.items.IItemHandler;
import IGoByJake.orefishfarm.platform.items.IItemHandlerModifiable;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.storage.base.CombinedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Fabric's item storages (Transfer API) as this mod's slot inventories, and this mod's inventories as storages. An
 * inventory block (chest, barrel, furnace...) keeps its slots; any other storage shows what it holds as slots plus
 * one more slot that puts things anywhere in it.
 */
final class FabricItems {
    private FabricItems() {}

    static IItemHandler wrap(Storage<ItemVariant> s) {
        if (s instanceof HandlerStorage h) return h.handler;
        if (s instanceof InventoryStorage inv) return new Slots(inv.getSlots());
        return new Views(s);
    }

    /** This mod's inventory as a storage (pipes, hoppers and other mods see it this way). */
    static Storage<ItemVariant> expose(IItemHandlerModifiable h) {
        return new HandlerStorage(h);
    }

    private static ItemStack stackOf(StorageView<ItemVariant> v) {
        return v.isResourceBlank() ? ItemStack.EMPTY : v.getResource().toStack((int) Math.min(Integer.MAX_VALUE, v.getAmount()));
    }

    // ------------------------------------------------------------------ storages as slots

    private record Slots(List<SingleSlotStorage<ItemVariant>> slots) implements IItemHandler {
        @Override
        public int getSlots() {
            return this.slots.size();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return stackOf(this.slots.get(slot));
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty()) return stack;
            try (Transaction tx = Transaction.openOuter()) {
                long n = this.slots.get(slot).insert(ItemVariant.of(stack), stack.getCount(), tx);
                if (!simulate) tx.commit();
                return stack.copyWithCount(stack.getCount() - (int) n);
            }
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            SingleSlotStorage<ItemVariant> s = this.slots.get(slot);
            if (amount <= 0 || s.isResourceBlank()) return ItemStack.EMPTY;
            ItemVariant v = s.getResource();
            try (Transaction tx = Transaction.openOuter()) {
                long n = s.extract(v, amount, tx);
                if (!simulate) tx.commit();
                return n <= 0 ? ItemStack.EMPTY : v.toStack((int) n);
            }
        }

        @Override
        public int getSlotLimit(int slot) {
            return (int) Math.min(Integer.MAX_VALUE, this.slots.get(slot).getCapacity());
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return insertItem(slot, stack.copyWithCount(1), true).isEmpty();
        }
    }

    /** What the storage holds, one slot each, then a slot that inserts anywhere. */
    private static final class Views implements IItemHandler {
        private final Storage<ItemVariant> storage;
        private final List<StorageView<ItemVariant>> views = new ArrayList<>();

        Views(Storage<ItemVariant> storage) {
            this.storage = storage;
            for (Iterator<StorageView<ItemVariant>> it = storage.iterator(); it.hasNext() && this.views.size() < 256; ) {
                StorageView<ItemVariant> v = it.next();
                if (!v.isResourceBlank()) this.views.add(v);
            }
        }

        @Override
        public int getSlots() {
            return this.views.size() + 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot < this.views.size() ? stackOf(this.views.get(slot)) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || slot < this.views.size() || !this.storage.supportsInsertion()) return stack;
            try (Transaction tx = Transaction.openOuter()) {
                long n = this.storage.insert(ItemVariant.of(stack), stack.getCount(), tx);
                if (!simulate) tx.commit();
                return stack.copyWithCount(stack.getCount() - (int) n);
            }
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot >= this.views.size() || amount <= 0) return ItemStack.EMPTY;
            StorageView<ItemVariant> v = this.views.get(slot);
            if (v.isResourceBlank()) return ItemStack.EMPTY;
            ItemVariant item = v.getResource();
            try (Transaction tx = Transaction.openOuter()) {
                long n = v.extract(item, amount, tx);
                if (!simulate) tx.commit();
                return n <= 0 ? ItemStack.EMPTY : item.toStack((int) n);
            }
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot >= this.views.size() && insertItem(slot, stack.copyWithCount(1), true).isEmpty();
        }
    }

    // ------------------------------------------------------------------ slots as a storage

    private static final class HandlerStorage extends CombinedStorage<ItemVariant, SlotStorage> {
        final IItemHandlerModifiable handler;

        HandlerStorage(IItemHandlerModifiable handler) {
            super(slotsOf(handler));
            this.handler = handler;
        }

        private static List<SlotStorage> slotsOf(IItemHandlerModifiable h) {
            List<SlotStorage> out = new ArrayList<>(h.getSlots());
            for (int i = 0; i < h.getSlots(); i++) out.add(new SlotStorage(h, i));
            return out;
        }
    }

    /** One slot; a transaction that is undone puts the slot back as it was. */
    private static final class SlotStorage extends SnapshotParticipant<ItemStack> implements SingleSlotStorage<ItemVariant> {
        private final IItemHandlerModifiable handler;
        private final int slot;

        SlotStorage(IItemHandlerModifiable handler, int slot) {
            this.handler = handler;
            this.slot = slot;
        }

        @Override
        public long insert(ItemVariant resource, long maxAmount, TransactionContext tx) {
            if (resource.isBlank() || maxAmount <= 0) return 0;
            ItemStack offer = resource.toStack((int) Math.min(maxAmount, resource.getItem().getMaxStackSize()));
            int n = offer.getCount() - this.handler.insertItem(this.slot, offer, true).getCount();
            if (n <= 0) return 0;
            updateSnapshots(tx);
            this.handler.insertItem(this.slot, resource.toStack(n), false);
            return n;
        }

        @Override
        public long extract(ItemVariant resource, long maxAmount, TransactionContext tx) {
            if (resource.isBlank() || maxAmount <= 0 || !resource.matches(this.handler.getStackInSlot(this.slot))) return 0;
            int n = this.handler.extractItem(this.slot, (int) Math.min(Integer.MAX_VALUE, maxAmount), true).getCount();
            if (n <= 0) return 0;
            updateSnapshots(tx);
            this.handler.extractItem(this.slot, n, false);
            return n;
        }

        @Override
        public boolean isResourceBlank() {
            return this.handler.getStackInSlot(this.slot).isEmpty();
        }

        @Override
        public ItemVariant getResource() {
            return ItemVariant.of(this.handler.getStackInSlot(this.slot));
        }

        @Override
        public long getAmount() {
            return this.handler.getStackInSlot(this.slot).getCount();
        }

        @Override
        public long getCapacity() {
            return this.handler.getSlotLimit(this.slot);
        }

        @Override
        protected ItemStack createSnapshot() {
            return this.handler.getStackInSlot(this.slot).copy();
        }

        @Override
        protected void readSnapshot(ItemStack snapshot) {
            this.handler.setStackInSlot(this.slot, snapshot);
        }
    }
}
