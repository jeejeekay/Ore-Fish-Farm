package IGoByJake.orefishfarm;

import IGoByJake.orefishfarm.data.FishData;
import IGoByJake.orefishfarm.platform.Platform;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/** The server's fish and food lists (tooltips, slot checks), its tackle data (JEI, tackle popup), and the tackle popup's clicks. */
public final class Network {
    /**
     * Raised whenever a message's contents change, so a client and a server of different builds refuse to talk instead
     * of misreading each other (the loader compares it when a player joins).
     */
    public static final String VERSION = "10";

    private Network() {}

    public static void register() {
        Platform p = Platform.get();
        p.serverToClient("fish_data", FishData.Synced.class, (msg, buf) -> FishData.write(buf), FishData::read, FishData::applySynced);
        p.serverToClient("tackle_data", IGoByJake.orefishfarm.tackle.Tackle.Synced.class, (msg, buf) -> IGoByJake.orefishfarm.tackle.Tackle.write(buf),
                IGoByJake.orefishfarm.tackle.Tackle::read, IGoByJake.orefishfarm.tackle.Tackle::applySynced);
        p.clientToServer("tackle_action", IGoByJake.orefishfarm.tackle.TackleEvents.Action.class, IGoByJake.orefishfarm.tackle.TackleEvents.Action::write,
                IGoByJake.orefishfarm.tackle.TackleEvents.Action::read, IGoByJake.orefishfarm.tackle.TackleEvents.Action::handle);
        IGoByJake.orefishfarm.pipe.PipePackets.register();
    }

    /** After a reload, or when a player joins (player given): sends the fish and tackle data to that player, or to everyone. */
    public static void datapackSync(MinecraftServer server, @Nullable ServerPlayer player) {
        FishData.Synced msg = new FishData.Synced(java.util.Map.of(), java.util.List.of(), java.util.Map.of(), java.util.Map.of(), java.util.Map.of(), java.util.Map.of(), java.util.Map.of()); // contents are written from FishData directly
        var tackle = new IGoByJake.orefishfarm.tackle.Tackle.Synced(java.util.Map.of()); // written from Tackle directly
        Platform p = Platform.get();
        if (player != null) {
            p.sendTo(player, msg);
            p.sendTo(player, tackle);
        } else {
            p.sendToAll(server, msg);
            p.sendToAll(server, tackle);
        }
    }
}
