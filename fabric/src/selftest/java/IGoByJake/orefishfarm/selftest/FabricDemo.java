package IGoByJake.orefishfarm.selftest;

import IGoByJake.orefishfarm.selftest.client.GlassDemo;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/** Runs {@link GlassDemo} on Fabric (build-only; never in the released jar). */
public final class FabricDemo implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            GlassDemo.tick();
            IGoByJake.orefishfarm.selftest.client.ScreenDemo.tick();
        });
    }
}
