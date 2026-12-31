package IGoByJake.orefishfarm.selftest;

import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.selftest.client.GlassDemo;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Runs {@link GlassDemo} on Forge (build-only; never in the released jar). */
@Mod.EventBusSubscriber(modid = OreFishFarm.MODID, value = Dist.CLIENT)
public final class ForgeDemo {
    private ForgeDemo() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            GlassDemo.tick();
            IGoByJake.orefishfarm.selftest.client.ScreenDemo.tick();
        }
    }
}
