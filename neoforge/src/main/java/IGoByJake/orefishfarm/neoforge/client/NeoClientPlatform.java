package IGoByJake.orefishfarm.neoforge.client;

import IGoByJake.orefishfarm.platform.ClientPlatform;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;

/** {@link ClientPlatform} on NeoForge. */
public final class NeoClientPlatform implements ClientPlatform {
    @Override
    public int guiLeft(AbstractContainerScreen<?> screen) {
        return screen.getLeftPos();
    }

    @Override
    public int guiTop(AbstractContainerScreen<?> screen) {
        return screen.getTopPos();
    }

    @Override
    public @Nullable Slot hoveredSlot(AbstractContainerScreen<?> screen) {
        return screen.getRawHoveredSlot();
    }
}
