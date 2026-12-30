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
    private static final boolean ON = "glass".equals(System.getProperty("orefishfarm.demo"));
    private static final int Y = 71;
    private static final List<String> LINES = new ArrayList<>();
    /** eye x y z, yaw, pitch; name of the picture taken there, or null */
    private record View(double x, double y, double z, float yaw, float pitch, String name) {}
    private static final List<View> PATH = new ArrayList<>();
    private static int ticks, at;
    private static volatile boolean drawn = true;

    private GlassDemo() {}

    private static void circle(String name, double cx, double cy, double cz, double r, double up) {
        int shots = 18, between = 4;
        for (int i = 0; i < shots * between; i++) {
            double a = Math.PI * 2 * i / (shots * between);
            look(cx + Math.sin(a) * r, cy + up, cz + Math.cos(a) * r, cx, cy, cz, i % between == 0 ? String.format(Locale.ROOT, "%s_%02d", name, i / between) : null);
        }
    }

    private static void pass(String name, double x0, double y0, double z0, double x1, double y1, double z1, double tx, double ty, double tz) {
        int shots = 14, between = 3;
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
        // a: the stepped tank, b: the pipes, c: lava, void and water with more tanks behind, and water in front
        circle("a1_low", 1.5, Y + 0.9, 1, 3.6, 0.1);
        circle("a2_mid", 1.5, Y + 0.9, 1, 3.6, 1.8);
        circle("a3_high", 1.5, Y + 0.9, 1, 2.6, 3.4);
        circle("b1_low", 12.5, Y + 0.8, 1, 3.2, 0.1);
        circle("b2_mid", 12.5, Y + 0.8, 1, 3.2, 1.8);
        circle("b3_high", 12.5, Y + 0.8, 1, 2.2, 3.0);
        circle("c1_low", 25, Y + 0.5, 1.5, 4.6, 0.2);
        circle("c2_mid", 25, Y + 0.5, 1.5, 4.6, 2.2);
        // close to the glass, looking along it
        pass("d1_along", -0.8, Y + 1.0, -0.35, 1.6, Y + 1.0, -0.35, 5, Y + 0.9, 0.3);
        pass("d2_over", -0.6, Y + 2.3, 0.4, 2.4, Y + 1.5, 0.6, 5, Y + 0.6, 1.0);
        pass("d3_pipe", 9.8, Y + 0.7, -0.2, 13.4, Y + 0.7, -0.2, 16, Y + 0.45, 0.8);
        pass("d4_row", 20.6, Y + 0.6, -0.3, 25.0, Y + 0.6, -0.3, 29, Y + 0.45, 0.9);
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
            l.setDayTime(6000);
            l.setWeatherParameters(100000, 0, false, false);
        });
        if (t == 2) mc.options.hideGui = true;
        if (t == 60) run.accept(GlassDemo::build);
        if (t == 100) run.accept(GlassDemo::fill);
        if (t < 200) return;
        if (at > 0) { // the picture of the last step's view
            View v = PATH.get(at - 1);
            if (v.name != null) Screenshot.grab(mc.gameDirectory, v.name + ".png", mc.getMainRenderTarget(), 1, c -> {});
        }
        if (at == PATH.size()) {
            finish(mc);
            return;
        }
        View v = PATH.get(at++);
        mc.player.setDeltaMovement(0, 0, 0);
        mc.player.setPos(v.x, v.y - mc.player.getEyeHeight(), v.z);
        mc.player.setYRot(v.yaw);
        mc.player.setXRot(v.pitch);
        mc.player.setOldPosAndRot();
    }

    private static void build(ServerLevel l, ServerPlayer p) {
        for (int x = -8; x <= 34; x++) for (int z = -8; z <= 10; z++) l.setBlockAndUpdate(new BlockPos(x, Y - 1, z), ((x + z & 1) == 0 ? Blocks.SMOOTH_STONE : Blocks.POLISHED_ANDESITE).defaultBlockState());
        Block tank = Registry.FISH_TANK.get(), pipe = Registry.PIPE_TANK.get();
        for (int z = 0; z <= 1; z++) {
            for (int x = 0; x <= 2; x++) l.setBlockAndUpdate(new BlockPos(x, Y, z), tank.defaultBlockState());
            for (int x = 0; x <= 1; x++) l.setBlockAndUpdate(new BlockPos(x, Y + 1, z), tank.defaultBlockState());
        }
        l.setBlockAndUpdate(new BlockPos(10, Y, 0), Blocks.CHEST.defaultBlockState());
        for (int x = 11; x <= 14; x++) l.setBlockAndUpdate(new BlockPos(x, Y, 0), pipe.defaultBlockState());
        for (int y = 1; y <= 2; y++) l.setBlockAndUpdate(new BlockPos(12, Y + y, 0), pipe.defaultBlockState());
        for (int z = 1; z <= 2; z++) l.setBlockAndUpdate(new BlockPos(14, Y, z), pipe.defaultBlockState());
        l.setBlockAndUpdate(new BlockPos(13, Y, 2), pipe.defaultBlockState());
        l.setBlockAndUpdate(new BlockPos(12, Y, 2), Blocks.CHEST.defaultBlockState());
        for (int x : new int[]{22, 24, 26}) l.setBlockAndUpdate(new BlockPos(x, Y, 1), tank.defaultBlockState());
        for (int x : new int[]{22, 23, 25, 26}) l.setBlockAndUpdate(new BlockPos(x, Y, 3), tank.defaultBlockState());
        // ordinary water, held in by barriers, in front of the row
        for (int x = 23; x <= 27; x++) for (int z = -2; z <= 0; z++) for (int y = 0; y <= 1; y++)
            l.setBlockAndUpdate(new BlockPos(x, Y + y, z), (x == 23 || x == 27 || z != -1 ? Blocks.BARRIER : Blocks.WATER).defaultBlockState());
    }

    private static TankBlockEntity tank(ServerLevel l, int x, int z) {
        return ((TankBlockEntity) l.getBlockEntity(new BlockPos(x, Y, z))).controllerOrSelf();
    }

    private static void add(ServerLevel l, TankBlockEntity t, Item... fish) {
        for (Item f : fish) {
            ItemStack s = FishBucketItem.of(f);
            FishGenes.ensure(s, l.random);
            LINES.add((t.insertFishAnywhere(s) ? "PASS " : "FAIL ") + f + " into a tank");
        }
    }

    private static void fill(ServerLevel l, ServerPlayer p) {
        add(l, tank(l, 0, 0), Registry.IRONPAIMA.get(), Registry.DORADO.get(), Registry.CUPRUM_EEL.get(), Registry.FUR_BEARING_TROUT.get());
        add(l, tank(l, 22, 3), Registry.DORADO.get());
        add(l, tank(l, 26, 1), Registry.IRONPAIMA.get());
        Aquarium.convert(l, tank(l, 22, 1), OreFishFarm.id("heated"), null);
        add(l, tank(l, 22, 1), Registry.DEBRIS_SNAIL.get());
        Aquarium.convert(l, tank(l, 24, 1), OreFishFarm.id("void"), null);
        add(l, tank(l, 24, 1), Registry.PEARL_EYE.get());
    }

    private static void finish(Minecraft mc) {
        LINES.add("glass switch " + IGoByJake.orefishfarm.client.GlassMode.NOW);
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
