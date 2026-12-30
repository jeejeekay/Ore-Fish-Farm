package IGoByJake.orefishfarm.fabric.client;

import IGoByJake.orefishfarm.platform.ClientPlatform;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;

/** {@link ClientPlatform} on Fabric. */
public final class FabricClientPlatform implements ClientPlatform {
    @Override
    public IGoByJake.orefishfarm.client.GlassMode glassMode() {
        var loader = net.fabricmc.loader.api.FabricLoader.getInstance();
        return loader.isModLoaded("sodium") || loader.isModLoaded("embeddium") ? IGoByJake.orefishfarm.client.GlassMode.SORTED : IGoByJake.orefishfarm.client.GlassMode.OWN_LAYER;
    }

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
        return screen.hoveredSlot;
    }
}
