package IGoByJake.orefishfarm.selftest;

import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.selftest.client.Demo;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Runs {@link Demo} on NeoForge (build-only; never in the released jar). */
@EventBusSubscriber(modid = OreFishFarm.MODID, value = Dist.CLIENT)
public final class NeoDemo {
    private NeoDemo() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        {
            Demo.tick();
            IGoByJake.orefishfarm.selftest.client.GlassDemo.tick();
            IGoByJake.orefishfarm.selftest.client.Gallery.tick();
        }
    }

    @SubscribeEvent
    public static void camera(net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent event) {
        if (IGoByJake.orefishfarm.selftest.client.Gallery.ON) event.setDistance(0F);
    }

    @SubscribeEvent
    public static void serverTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        IGoByJake.orefishfarm.selftest.client.Gallery.serverTick(event.getServer());
    }

    @SubscribeEvent
    public static void drawn(ScreenEvent.Render.Post e) {
        Demo.drawn(e.getScreen(), e.getGuiGraphics());
    }
}
