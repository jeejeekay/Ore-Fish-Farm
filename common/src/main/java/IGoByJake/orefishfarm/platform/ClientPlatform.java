package IGoByJake.orefishfarm.platform;


import java.util.ServiceLoader;

/**
 * The client-only things each loader does its own way (kept apart from {@link Platform} so a server never loads
 * client classes). Found the same way: {@code META-INF/services/IGoByJake.orefishfarm.platform.ClientPlatform}.
 */
public interface ClientPlatform {
    static ClientPlatform get() {
        return Holder.INSTANCE;
    }

    final class Holder {
        private Holder() {}

        static final ClientPlatform INSTANCE = ServiceLoader.load(ClientPlatform.class, ClientPlatform.class.getClassLoader()).findFirst()
                .orElseThrow(() -> new IllegalStateException("Ore Fish Farm: no client platform for this loader"));
    }

    /** How the outer glass is drawn: depends on the renderer mod installed, if any. */
    IGoByJake.orefishfarm.client.GlassMode glassMode();

    /** Where a container screen's panel starts. */
    int guiLeft(net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> screen);

    int guiTop(net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> screen);

    /** The slot under the mouse, or null. */
    @org.jetbrains.annotations.Nullable
    net.minecraft.world.inventory.Slot hoveredSlot(net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> screen);
}
