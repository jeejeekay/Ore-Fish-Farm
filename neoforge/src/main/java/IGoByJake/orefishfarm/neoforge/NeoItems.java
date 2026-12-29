package IGoByJake.orefishfarm.neoforge;

import IGoByJake.orefishfarm.platform.items.IItemHandler;
import IGoByJake.orefishfarm.platform.items.IItemHandlerModifiable;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.ArrayList;
import java.util.List;

/** NeoForge's item storages (its transfer API, slots with transactions) as this mod's slot inventories, and this mod's as storages. */
final class NeoItems {
    private NeoItems() {}

    /** Another mod's inventory, for the shared code. */
    static IItemHandler wrap(ResourceHandler<ItemResource> h) {
        return h instanceof Exposed e ? e.inner : new Wrapped(h);
    }

    /** This mod's inventory, for NeoForge's capability. */
    static ResourceHandler<ItemResource> expose(IItemHandlerModifiable h) {
        return new Exposed(h);
    }

    private record Wrapped(ResourceHandler<ItemResource> inner) implements IItemHandler {
        @Override
        public int getSlots() {
            return this.inner.size();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            ItemResource r = this.inner.getResource(slot);
            return r.isEmpty() ? ItemStack.EMPTY : r.toStack(this.inner.getAmountAsInt(slot));
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty()) return stack;
            try (Transaction tx = Transaction.openRoot()) {
                int n = this.inner.insert(slot, ItemResource.of(stack), stack.getCount(), tx);
                if (!simulate) tx.commit();
                return stack.copyWithCount(stack.getCount() - n);
            }
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            ItemResource r = this.inner.getResource(slot);
            if (amount <= 0 || r.isEmpty()) return ItemStack.EMPTY;
            try (Transaction tx = Transaction.openRoot()) {
                int n = this.inner.extract(slot, r, amount, tx);
                if (!simulate) tx.commit();
                return n <= 0 ? ItemStack.EMPTY : r.toStack(n);
            }
        }

        @Override
        public int getSlotLimit(int slot) {
            return this.inner.getCapacityAsInt(slot, ItemResource.EMPTY);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return !stack.isEmpty() && this.inner.isValid(slot, ItemResource.of(stack));
        }
    }

    /** Changes are made at once; a transaction that is undone puts each touched slot back as it was. */
    private static final class Exposed implements ResourceHandler<ItemResource> {
        final IItemHandlerModifiable inner;
        private final List<SlotJournal> journals = new ArrayList<>();

        Exposed(IItemHandlerModifiable inner) {
            this.inner = inner;
            for (int i = 0; i < inner.getSlots(); i++) this.journals.add(new SlotJournal(inner, i));
        }

        @Override
        public int size() {
            return this.journals.size();
        }

        @Override
        public ItemResource getResource(int slot) {
            return ItemResource.of(this.inner.getStackInSlot(slot));
        }

        @Override
        public long getAmountAsLong(int slot) {
            return this.inner.getStackInSlot(slot).getCount();
        }

        @Override
        public long getCapacityAsLong(int slot, ItemResource resource) {
            return resource.isEmpty() ? this.inner.getSlotLimit(slot) : Math.min(this.inner.getSlotLimit(slot), resource.getMaxStackSize());
        }

        @Override
        public boolean isValid(int slot, ItemResource resource) {
            return !resource.isEmpty() && this.inner.isItemValid(slot, resource.toStack());
        }

        @Override
        public int insert(int slot, ItemResource resource, int amount, TransactionContext tx) {
            if (resource.isEmpty() || amount <= 0) return 0;
            ItemStack offer = resource.toStack(Math.min(amount, resource.getMaxStackSize()));
            int n = offer.getCount() - this.inner.insertItem(slot, offer, true).getCount();
            if (n <= 0) return 0;
            this.journals.get(slot).updateSnapshots(tx);
            this.inner.insertItem(slot, resource.toStack(n), false);
            return n;
        }

        @Override
        public int extract(int slot, ItemResource resource, int amount, TransactionContext tx) {
            if (resource.isEmpty() || amount <= 0 || !resource.matches(this.inner.getStackInSlot(slot))) return 0;
            int n = this.inner.extractItem(slot, amount, true).getCount();
            if (n <= 0) return 0;
            this.journals.get(slot).updateSnapshots(tx);
            this.inner.extractItem(slot, n, false);
            return n;
        }
    }

    private static final class SlotJournal extends SnapshotJournal<ItemStack> {
        private final IItemHandlerModifiable inner;
        private final int slot;

        SlotJournal(IItemHandlerModifiable inner, int slot) {
            this.inner = inner;
            this.slot = slot;
        }

        @Override
        protected ItemStack createSnapshot() {
            return this.inner.getStackInSlot(this.slot).copy();
        }

        @Override
        protected void revertToSnapshot(ItemStack was) {
            this.inner.setStackInSlot(this.slot, was);
        }
    }
}
