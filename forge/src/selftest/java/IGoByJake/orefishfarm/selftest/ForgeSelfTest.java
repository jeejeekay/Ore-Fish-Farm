package IGoByJake.orefishfarm.selftest;

import IGoByJake.orefishfarm.OreFishFarm;
import net.minecraft.core.Direction;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Starts {@link SelfTest} on the first server tick (build-only; never in the released jar). */
@Mod.EventBusSubscriber(modid = OreFishFarm.MODID)
public final class ForgeSelfTest {
    private ForgeSelfTest() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !SelfTest.wanted()) return;
        var server = event.getServer();
        SelfTest.run(server, FakePlayerFactory.getMinecraft(server.overworld()), (level, tank) -> {
            var be = level.getBlockEntity(tank);
            SelfTest.check("tank item capability", be != null && be.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).isPresent(), "");
        });
    }
}
