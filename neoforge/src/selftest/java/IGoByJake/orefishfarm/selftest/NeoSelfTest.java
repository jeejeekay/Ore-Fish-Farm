package IGoByJake.orefishfarm.selftest;

import IGoByJake.orefishfarm.OreFishFarm;
import net.minecraft.core.Direction;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.TickEvent;

/** Starts {@link SelfTest} on the first server tick (build-only; never in the released jar). */
@Mod.EventBusSubscriber(modid = OreFishFarm.MODID)
public final class NeoSelfTest {
    private NeoSelfTest() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !SelfTest.wanted()) return;
        var server = event.getServer();
        SelfTest.run(server, FakePlayerFactory.getMinecraft(server.overworld()), (level, tank) ->
                SelfTest.check("tank item capability", level.getCapability(Capabilities.ItemHandler.BLOCK, tank, Direction.UP) != null, ""));
    }
}
