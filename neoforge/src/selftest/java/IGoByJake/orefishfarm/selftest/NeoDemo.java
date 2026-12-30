package IGoByJake.orefishfarm.selftest;

import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.selftest.client.Demo;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.event.TickEvent;

/** Runs {@link Demo} on NeoForge (build-only; never in the released jar). */
@Mod.EventBusSubscriber(modid = OreFishFarm.MODID, value = Dist.CLIENT)
public final class NeoDemo {
    private NeoDemo() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            Demo.tick();
            IGoByJake.orefishfarm.selftest.client.GlassDemo.tick();
        }
    }

    @SubscribeEvent
    public static void drawn(ScreenEvent.Render.Post e) {
        Demo.drawn(e.getScreen(), e.getGuiGraphics());
    }
}
