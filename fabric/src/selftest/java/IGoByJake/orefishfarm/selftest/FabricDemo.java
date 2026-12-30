package IGoByJake.orefishfarm.selftest;

import IGoByJake.orefishfarm.selftest.client.Demo;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;

/** Runs {@link Demo} on Fabric (build-only; never in the released jar). */
public final class FabricDemo implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            Demo.tick();
            IGoByJake.orefishfarm.selftest.client.GlassDemo.tick();
        });
        // last of all: Fabric shuffles the order of mods in development, and drawn before the real mouse the popup would close again each frame
        var last = IGoByJake.orefishfarm.OreFishFarm.id("last");
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            var drawn = ScreenEvents.afterRender(screen);
            drawn.addPhaseOrdering(net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, last);
            drawn.register(last, (s, g, mx, my, delta) -> Demo.drawn(s, g));
        });
    }
}
