package IGoByJake.orefishfarm.selftest;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.core.Direction;

/** Starts {@link SelfTest} on the first server tick (build-only; never in the released jar). */
public final class FabricSelfTest implements ModInitializer {
    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!SelfTest.wanted()) return;
            SelfTest.run(server, FakePlayer.get(server.overworld()), (level, tank) ->
                    SelfTest.check("tank item storage", ItemStorage.SIDED.find(level, tank, Direction.UP) != null, ""));
        });
    }
}
