package IGoByJake.orefishfarm.selftest.client;

import IGoByJake.orefishfarm.FishBucketItem;
import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.block.Aquarium;
import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.data.FishGenes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Build-only: walks the camera round tanks and pipes without ever stopping, at several heights and close along the
 * glass, and saves pictures on the way. Run once as it is and once with a performance mod, so the two can be compared.
 * Run with {@code -Dorefishfarm.demo=glass}.
 */
public final class GlassDemo {
    private static final boolean ON = System.getProperty("orefishfarm.demo") != null;
    private static final int Y = 71;
    private static final List<String> LINES = new ArrayList<>();
    /** eye x y z, yaw, pitch; name of the picture taken there, or null */
    private record View(double x, double y, double z, float yaw, float pitch, String name) {}
    private static final List<View> PATH = new ArrayList<>();
    private static int ticks, at;
    private static volatile boolean drawn = true;

    private GlassDemo() {}

    private static void circle(String name, double cx, double cy, double cz, double r, double up) {
        int shots = 24, between = 6;
        for (int i = 0; i < shots * between; i++) {
            double a = Math.PI * 2 * i / (shots * between);
            look(cx + Math.sin(a) * r, cy + up, cz + Math.cos(a) * r, cx, cy, cz, i % between == 0 ? String.format(Locale.ROOT, "%s_%02d", name, i / between) : null);
        }
    }

    private static void pass(String name, double x0, double y0, double z0, double x1, double y1, double z1, double tx, double ty, double tz) {
        int shots = 15, between = 2;
        for (int i = 0; i < shots * between; i++) {
            double k = i / (double) (shots * between - 1);
            look(x0 + (x1 - x0) * k, y0 + (y1 - y0) * k, z0 + (z1 - z0) * k, tx, ty, tz, i % between == 0 ? String.format(Locale.ROOT, "%s_%02d", name, i / between) : null);
        }
    }

    private static void look(double x, double y, double z, double tx, double ty, double tz, String name) {
        double dx = tx - x, dy = ty - y, dz = tz - z;
        PATH.add(new View(x, y, z, (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) Math.toDegrees(-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))), name));
    }

    static {
        // a: 3x2x2 stepped, e: a tower of 3 beside one of 2, f: 2 beside 1, g: an L with a tower in its corner
        circle("a1", 1.5, Y + 0.9, 1, 3.0, 0.1);
        circle("e1", 10.5, Y + 1.2, 1, 2.2, 0.0);
        circle("e2", 10.5, Y + 1.2, 1, 2.0, 1.6);
        circle("f1", 17.5, Y + 0.8, 1, 1.9, 0.3);
        circle("g1", 25, Y + 0.9, 1, 2.7, 0.2);
        // past the walls' planes in tiny steps, looking along them
        pass("p1", 8.9, Y + 1.5, -0.6, 10.6, Y + 1.5, -0.6, 10.5, Y + 1.2, 1.5);
        pass("p2", 9.6, Y + 1.5, -0.7, 9.6, Y + 1.5, 0.7, 10.4, Y + 1.3, 1.2);
        pass("p3", 9.7, Y + 1.9, 2.9, 11.5, Y + 1.9, 2.5, 10.5, Y + 1.2, 0.8);
        pass("p4", 16.6, Y + 1.2, -0.5, 18.4, Y + 1.2, -0.5, 17.5, Y + 0.7, 1.2);
        pass("p5", -0.5, Y + 1.4, -0.6, 1.4, Y + 1.4, -0.35, 1.8, Y + 0.9, 1.2);
        pass("p6", 23.4, Y + 1.5, -0.6, 25.5, Y + 1.5, -0.4, 25, Y + 0.9, 1.3);
    }

    /** Every client tick (each loader calls this). */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (!ON || mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || !drawn) return;
        drawn = false;
        mc.schedule(() -> drawn = true); // runs after the next frame, so every step is really drawn
        try {
            step(mc, ticks++);
        } catch (Throwable e) {
            java.io.StringWriter w = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(w));
            LINES.add("FAIL step " + ticks + ": " + w);
            finish(mc);
        }
    }

    private static void step(Minecraft mc, int t) {
        var server = mc.getSingleplayerServer();
        java.util.function.Consumer<java.util.function.BiConsumer<ServerLevel, ServerPlayer>> run =
                r -> server.execute(() -> {
                    try {
                        r.accept(server.overworld(), server.getPlayerList().getPlayers().get(0));
                    } catch (Throwable e) {
                        LINES.add("FAIL server side at " + t + ": " + e);
                        e.printStackTrace();
                    }
                });
        if (t == 1) run.accept((l, p) -> {
            p.setGameMode(GameType.SPECTATOR);
            p.teleportTo(l, 12, Y + 2, -4, java.util.Set.of(), 0F, 10F, true);
            l.getServer().getCommands().performPrefixedCommand(l.getServer().createCommandSourceStack(), "time set 6000");
            l.getServer().getCommands().performPrefixedCommand(l.getServer().createCommandSourceStack(), "weather clear 5000s");
        });
        if (t == 60) run.accept(GlassDemo::build);
        if (t == 100) run.accept(GlassDemo::fill);
        if (t < 200) return;
        if (at < LEN) { // first: walking, never stopping
            if (at > 0 && PATH.get(at - 1).name != null) Screenshot.grab(mc.gameDirectory, "walk_" + PATH.get(at - 1).name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
            go(mc, PATH.get(at++), 0);
            return;
        }
        if (refs == null) refs = PATH.stream().filter(v -> v.name != null).toList();
        int k = (t - 200 - LEN) / 10, n = (t - 200 - LEN) % 10; // then: the same places, each reached from far away
        if (k < refs.size()) {
            if (n == 0) go(mc, refs.get(k), 3.3);
            if (n == 4) go(mc, refs.get(k), 0);
            if (n == 9) Screenshot.grab(mc.gameDirectory, "ref_" + refs.get(k).name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
            return;
        }
        int q = t - 200 - LEN - refs.size() * 10, a = q / 60;
        if (a >= ALPHAS.length * 2) {
            finish(mc);
            return;
        }
        if (q % 60 == 1) {
            IGoByJake.orefishfarm.client.TankExtrasModel.LAVA = ALPHAS[a % ALPHAS.length] << 24 | 0xFFFFFF;
            IGoByJake.orefishfarm.client.TankExtrasModel.clearCache();
            for (BlockPos b : BlockPos.betweenClosed(33, Y, 0, 35, Y + 1, 1)) mc.level.sendBlockUpdated(b.immutable(), mc.level.getBlockState(b), mc.level.getBlockState(b), 0);
            look(a < ALPHAS.length ? 34.5 : 31.9, Y + (a < ALPHAS.length ? 1.3 : 1.9), a < ALPHAS.length ? -2.4 : -1.2, 34.5, Y + 0.7, 1, null);
        }
        go(mc, PATH.get(PATH.size() - 1), 0);
        if (q % 60 == 58) Screenshot.grab(mc.gameDirectory, String.format("lava_%d_%02x.png", a / ALPHAS.length, ALPHAS[a % ALPHAS.length]), mc.gameRenderer.mainRenderTarget(), 1, c -> {});
        if (q % 60 == 59) PATH.remove(PATH.size() - 1);
    }

    private static List<View> refs;
    private static final int LEN = PATH.size();
    private static final int[] ALPHAS = {0xB4, 0x98, 0x80, 0x68, 0x50};

    private static void go(Minecraft mc, View v, double off) {
        mc.player.setDeltaMovement(0, 0, 0);
        mc.player.setPos(v.x, v.y - mc.player.getEyeHeight() + off, v.z - off);
        mc.player.setYRot(v.yaw);
        mc.player.setXRot(v.pitch);
        mc.player.setOldPosAndRot();
    }

    private static void build(ServerLevel l, ServerPlayer p) {
        for (int x = -8; x <= 42; x++) for (int z = -8; z <= 10; z++) l.setBlockAndUpdate(new BlockPos(x, Y - 1, z), ((x + z & 1) == 0 ? Blocks.SMOOTH_STONE : Blocks.POLISHED_ANDESITE).defaultBlockState());
        Block tank = Registry.FISH_TANK.get();
        int[][] at = {{0, 0, 0}, {1, 0, 0}, {2, 0, 0}, {0, 0, 1}, {1, 0, 1}, {2, 0, 1}, {0, 1, 0}, {1, 1, 0}, {0, 1, 1}, {1, 1, 1},
                {10, 0, 0}, {10, 1, 0}, {10, 2, 0}, {10, 0, 1}, {10, 1, 1}, {17, 0, 0}, {17, 1, 0}, {17, 0, 1},
                {24, 0, 0}, {25, 0, 0}, {24, 0, 1}, {24, 1, 0}, {33, 0, 0}, {34, 0, 0}, {35, 0, 0}, {33, 0, 1}, {34, 0, 1}, {35, 0, 1}, {33, 1, 1}, {34, 1, 1}, {35, 1, 1}};
        for (int[] b : at) l.setBlockAndUpdate(new BlockPos(b[0], Y + b[1], b[2]), tank.defaultBlockState());
    }

    private static TankBlockEntity tank(ServerLevel l, int x, int z) {
        return ((TankBlockEntity) l.getBlockEntity(new BlockPos(x, Y, z))).controllerOrSelf();
    }

    private static void add(ServerLevel l, TankBlockEntity t, Item... fish) {
        for (Item f : fish) {
            ItemStack s = FishBucketItem.of(f);
            FishGenes.ensure(s, l.getRandom());
            LINES.add((t.insertFishAnywhere(s) ? "PASS " : "FAIL ") + f + " into a tank");
        }
    }

    private static void fill(ServerLevel l, ServerPlayer p) {
        Aquarium.convert(l, tank(l, 33, 0), OreFishFarm.id("heated"), null);
        add(l, tank(l, 33, 0), Registry.DEBRIS_SNAIL.get(), Registry.ANGLOWFISH.get(), Registry.OBSIDMARLIN.get(), Registry.STONEFISH.get());
    }

    private static void finish(Minecraft mc) {
        LINES.add(LINES.stream().anyMatch(s -> s.startsWith("FAIL")) ? "RESULT FAIL" : "RESULT PASS");
        try {
            Files.write(Path.of("demo.txt"), LINES);
        } catch (java.io.IOException e) {
            e.printStackTrace();
        }
        ticks = Integer.MIN_VALUE;
        mc.stop();
    }
}
