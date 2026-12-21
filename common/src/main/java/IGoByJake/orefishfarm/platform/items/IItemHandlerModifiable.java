package IGoByJake.orefishfarm.platform.items;

import net.minecraft.world.item.ItemStack;

/** An {@link IItemHandler} whose slots can be set directly. */
public interface IItemHandlerModifiable extends IItemHandler {
    void setStackInSlot(int slot, ItemStack stack);
}
