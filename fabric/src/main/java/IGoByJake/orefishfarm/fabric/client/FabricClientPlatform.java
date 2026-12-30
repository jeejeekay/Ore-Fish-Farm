package IGoByJake.orefishfarm.fabric.client;

import IGoByJake.orefishfarm.platform.ClientPlatform;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;

/** {@link ClientPlatform} on Fabric. */
public final class FabricClientPlatform implements ClientPlatform {
    @Override
    public int guiLeft(AbstractContainerScreen<?> screen) {
        return screen.leftPos;
    }

    @Override
    public int guiTop(AbstractContainerScreen<?> screen) {
        return screen.topPos;
    }

    @Override
    public @Nullable Slot hoveredSlot(AbstractContainerScreen<?> screen) {
        var w = screen.getHoveredSlot();
        return w == null ? null : w.slot();
    }
}
