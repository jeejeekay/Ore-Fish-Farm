package IGoByJake.orefishfarm.selftest.client;

import IGoByJake.orefishfarm.FishBucketItem;
import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.block.Aquarium;
import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.block.TankRole;
import IGoByJake.orefishfarm.data.FishGenes;
import IGoByJake.orefishfarm.data.StackData;
import IGoByJake.orefishfarm.fishing.LiveCatch;
import IGoByJake.orefishfarm.pipe.PipeMenu;
import IGoByJake.orefishfarm.pipe.PipeNet;
import IGoByJake.orefishfarm.pipe.PipeNetworks;
import IGoByJake.orefishfarm.platform.ClientPlatform;
import IGoByJake.orefishfarm.platform.Platform;
import IGoByJake.orefishfarm.tackle.Tackle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** Build-only: furnished scenes and pictures of them for the mod's web pages. Run with -Dorefishfarm.demo=gallery. */
public final class Gallery {
    private static final boolean ON = "gallery".equals(System.getProperty("orefishfarm.demo"));
    private static final int G = -60; // the first block above the flat world's grass
    private static final List<String> LINES = new ArrayList<>();

    /** Waits this long and this many drawn frames after the step before, then runs. */
    private record Step(long ms, int frames, Runnable run) {}
    private static final List<Step> STEPS = new ArrayList<>();
    private static int at, frames, since;
    private static long last;
    private static boolean armed, done;
    private static Marker eye;
    private static double ex, ey, ez;
    private static float eyaw, epitch;
    private static final List<Integer> SHELF = new ArrayList<>();
    private record Later(int tick, Runnable run) {}
    private static final List<Later> LATER = new ArrayList<>();

    private Gallery() {}

    // ------------------------------------------------------------------ running

    public static void serverTick(net.minecraft.server.MinecraftServer s) {
        if (!ON) return;
        List<Later> due = new ArrayList<>();
        synchronized (LATER) {
            for (Later l : LATER) if (l.tick <= s.getTickCount()) due.add(l);
            LATER.removeAll(due);
        }
        for (Later l : due) l.run.run();
    }

    private static void later(ServerLevel l, int ticks, Runnable r) {
        synchronized (LATER) {
            LATER.add(new Later(l.getServer().getTickCount() + ticks, r));
        }
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (!ON || done || mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (!armed) {
            armed = true;
            mc.tell(() -> {
                armed = false;
                frames++;
            });
        }
        if (STEPS.isEmpty()) script();
        try {
            holdCamera(mc);
            for (int id : SHELF) if (mc.level.getEntity(id) instanceof Mob m) wet(m);
            if (at < STEPS.size()) {
                Step s = STEPS.get(at);
                if (System.currentTimeMillis() - last < s.ms || frames - since < s.frames) return;
                at++;
                s.run.run();
                last = System.currentTimeMillis();
                since = frames;
            } else finish(mc);
        } catch (Throwable e) {
            java.io.StringWriter w = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(w));
            LINES.add("FAIL step " + at + ": " + w);
        }
    }

    /** The fish on the shelf are shown as they look in water, not lying on their side. */
    private static void wet(Entity e) {
        try {
            var f = Entity.class.getDeclaredField("wasTouchingWater");
            f.setAccessible(true);
            f.setBoolean(e, true);
        } catch (ReflectiveOperationException x) {
            LINES.add("FAIL " + x);
            SHELF.clear();
        }
    }

    private static void holdCamera(Minecraft mc) {
        if (eye == null || eye.level() != mc.level) eye = new Marker(EntityType.MARKER, mc.level);
        eye.setPos(ex, ey, ez);
        eye.setYRot(eyaw);
        eye.setXRot(epitch);
        eye.setOldPosAndRot();
        if (mc.getCameraEntity() != eye) mc.setCameraEntity(eye);
    }

    private static void finish(Minecraft mc) {
        done = true;
        LINES.add("RESULT " + (LINES.stream().anyMatch(s -> s.startsWith("FAIL")) ? "FAIL" : "PASS"));
        try {
            Thread.sleep(8000); // the last pictures are still being written
            Files.write(Path.of("demo.txt"), LINES);
        } catch (Exception e) {
            e.printStackTrace();
        }
        mc.stop();
    }

    // ------------------------------------------------------------------ script words

    private static void step(long ms, int frames, Runnable r) {
        STEPS.add(new Step(ms, frames, r));
    }

    private static void server(long ms, BiConsumer<ServerLevel, ServerPlayer> r) {
        step(ms, 1, () -> {
            var s = Minecraft.getInstance().getSingleplayerServer();
            s.execute(() -> {
                ServerPlayer p = s.getPlayerList().getPlayers().get(0);
                try {
                    r.accept(p.serverLevel(), p);
                } catch (Throwable e) {
                    java.io.StringWriter w = new java.io.StringWriter();
                    e.printStackTrace(new java.io.PrintWriter(w));
                    LINES.add("FAIL server: " + w);
                }
            });
        });
    }

    private static void cam(double x, double y, double z, double tx, double ty, double tz, int fov) {
        step(0, 0, () -> camNow(x, y, z, tx, ty, tz, fov));
    }

    private static void camNow(double x, double y, double z, double tx, double ty, double tz, int fov) {
        double dx = tx - x, dy = ty - y, dz = tz - z;
        ex = x;
        ey = y;
        ez = z;
        eyaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        epitch = (float) Math.toDegrees(-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        Minecraft.getInstance().options.fov().set(fov);
    }

    /** Waits for the view to be built, then takes several pictures so the best fish can be picked. */
    private static void shots(String name, int n, long first, long gap) {
        for (int i = 0; i < n; i++) {
            String f = name + "_" + (char) ('a' + i);
            step(i == 0 ? first : gap, i == 0 ? 8 : 2, () -> {
                Screenshot.grab(Minecraft.getInstance().gameDirectory, f + ".png", Minecraft.getInstance().getMainRenderTarget(), c -> {});
                LINES.add("shot " + f);
            });
        }
    }

    private static void cmd(ServerLevel l, String... commands) {
        var src = l.getServer().createCommandSourceStack().withLevel(l).withPermission(4).withSuppressedOutput();
        for (String c : commands) {
            boolean[] ok = {false};
            l.getServer().getCommands().performPrefixedCommand(src.withCallback((s, r) -> ok[0] = s), c);
            if (!ok[0]) LINES.add("note: did nothing: " + c);
        }
    }

    private static String box(int x0, int y0, int z0, int x1, int y1, int z1, String block) {
        return "fill " + x0 + " " + y0 + " " + z0 + " " + x1 + " " + y1 + " " + z1 + " " + block;
    }

    private static String set(int x, int y, int z, String block) {
        return "setblock " + x + " " + y + " " + z + " " + block;
    }

    private static void go(String dim, double x, double y, double z) {
        server(0, (l, p) -> {
            ServerLevel to = switch (dim) {
                case "nether" -> l.getServer().getLevel(Level.NETHER);
                case "end" -> l.getServer().getLevel(Level.END);
                default -> l.getServer().overworld();
            };
            p.setGameMode(GameType.SPECTATOR);
            p.teleportTo(to, x, y, z, 0F, 0F);
        });
    }

    // ------------------------------------------------------------------ fish and tanks

    private static ItemStack bucket(ServerLevel l, Item species) {
        ItemStack s = species == Items.COD ? new ItemStack(Items.COD_BUCKET) : species == Items.SALMON ? new ItemStack(Items.SALMON_BUCKET)
                : species == Items.TROPICAL_FISH ? new ItemStack(Items.TROPICAL_FISH_BUCKET) : FishBucketItem.of(species);
        FishGenes.ensure(s, l.random);
        return s;
    }

    private static TankBlockEntity tank(ServerLevel l, int x, int y, int z) {
        return ((TankBlockEntity) l.getBlockEntity(new BlockPos(x, y, z))).controllerOrSelf();
    }

    private static void add(ServerLevel l, TankBlockEntity t, Item... fish) {
        for (Item f : fish) {
            ItemStack b = bucket(l, f);
            if (t.isForeign(b)) LINES.add("FAIL " + f + " doesn't live in this tank");
            else if (!t.insertFishAnywhere(b)) LINES.add("FAIL no room for " + f);
        }
        t.insertShared(new ItemStack(Registry.FISH_FOOD.get(), 64));
    }

    private static void baby(ServerLevel l, TankBlockEntity t, Item... fish) {
        for (Item f : fish) {
            ItemStack b = new ItemStack(f);
            FishGenes.ensure(b, l.random);
            StackData.edit(b, x -> x.getCompound(FishGenes.KEY).putBoolean("Newborn", true));
            if (!t.insertFishAnywhere(b)) LINES.add("FAIL no room for a baby " + f);
        }
    }

    private static final String TANK = "orefishfarm:fish_tank", PIPE = "orefishfarm:pipe_tank", LIGHT = "light[level=15]";

    // ------------------------------------------------------------------ the scenes

    private static void script() {
        Minecraft mc = Minecraft.getInstance();
        step(3000, 5, () -> {
            mc.options.hideGui = true;
            mc.getToasts().clear();
        });
        server(0, (l, p) -> cmd(l, "gamerule doMobSpawning false", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule sendCommandFeedback false",
                "gamerule announceAdvancements false", "gamerule randomTickSpeed 0", "gamerule doFireTick false", "gamerule commandModificationBlockLimit 200000", "difficulty peaceful", "weather clear", "time set 6000"));

        hall();
        garden();
        workshop();
        power();
        shelf();
        pond();
        nether();
        end();
        step(1000, 2, () -> {});
    }

    private static void hall() {
        go("overworld", 10, G + 3, 3);
        server(4000, (l, p) -> {
            cmd(l, box(-1, G - 1, -1, 20, G + 7, 12, "spruce_planks"), box(0, G, 0, 19, G + 6, 11, "air"),
                    box(-1, G + 7, -1, 20, G + 7, 12, "dark_oak_planks"), box(-1, G - 1, 2, 20, G - 1, 7, "spruce_planks"),
                    box(0, G, 12, 19, G, 12, "stone_bricks"),
                    // backs of the three tanks
                    box(5, G + 1, 12, 14, G + 5, 12, "dark_prismarine"), box(0, G + 1, 12, 3, G + 5, 12, "nether_bricks"), box(16, G + 1, 12, 19, G + 5, 12, "purpur_block"),
                    box(0, G + 6, 12, 19, G + 6, 12, "stripped_dark_oak_log[axis=x]"));
            for (int x : new int[]{4, 15}) cmd(l, box(x, G, 11, x, G + 6, 11, "stripped_dark_oak_log"), box(x, G, 12, x, G + 6, 12, "dark_oak_log"));
            for (int x : new int[]{0, 4, 15, 19}) cmd(l, box(x, G + 6, 0, x, G + 6, 11, "stripped_dark_oak_log[axis=z]"));
            // stands
            cmd(l, box(5, G, 8, 14, G, 11, "polished_deepslate"), box(5, G, 7, 14, G, 7, "polished_deepslate_stairs[facing=south]"),
                    box(0, G, 8, 3, G, 11, "polished_blackstone"), box(0, G, 7, 3, G, 7, "polished_blackstone_stairs[facing=south]"),
                    box(16, G, 8, 19, G, 11, "end_stone_bricks"), box(16, G, 7, 19, G, 7, "end_stone_brick_stairs[facing=south]"));
            // windows
            for (int x : new int[]{-1, 20}) for (int z : new int[]{1, 5}) cmd(l, box(x, G + 2, z, x, G + 4, z + 2, "glass"));
            // floor
            cmd(l, box(6, G, 2, 13, G, 5, "cyan_carpet"), box(7, G, 3, 12, G, 4, "light_blue_carpet"));
            // lanterns
            for (int[] a : new int[][]{{2, 4}, {7, 5}, {12, 5}, {17, 4}, {10, 1}}) cmd(l, set(a[0], G + 6, a[1], "chain"), set(a[0], G + 5, a[1], "lantern[hanging=true]"));
            for (int x = 1; x <= 19; x += 3) for (int z : new int[]{1, 6}) cmd(l, set(x, G + 4, z, "light[level=13]"));
            // plants and things
            cmd(l, set(4, G, 7, "potted_fern"), set(15, G, 7, "potted_warped_roots"), set(5, G + 1, 8, "potted_azalea_bush"), set(14, G + 1, 8, "potted_bamboo"),
                    set(0, G, 5, "barrel[facing=up]"), set(0, G, 4, "barrel[facing=east]"), set(0, G + 1, 4, "potted_blue_orchid"), set(19, G, 4, "bookshelf"), set(19, G, 5, "bookshelf"), set(19, G + 1, 5, "potted_cornflower"),
                    set(3, G + 1, 8, "potted_crimson_fungus"), set(16, G + 1, 8, "end_rod[facing=up]"), set(19, G + 1, 8, "end_rod[facing=up]"), set(0, G + 1, 8, "candle[candles=3,lit=true]"));
            cmd(l, box(6, G + 1, 9, 13, G + 3, 10, TANK), box(1, G + 1, 9, 2, G + 2, 10, TANK), box(17, G + 1, 9, 18, G + 2, 10, TANK));
            cmd(l, box(5, G + 5, 9, 14, G + 5, 10, "light[level=13]"));
            cmd(l, "summon cat 10.9 " + G + " 6.2 {NoAI:1b,Sitting:1b,Rotation:[8f,-12f],variant:\"minecraft:red\",PersistenceRequired:1b}");
        });
        server(1500, (l, p) -> {
            Aquarium.convert(l, tank(l, 1, G + 1, 9), OreFishFarm.id("heated"), null);
            Aquarium.convert(l, tank(l, 17, G + 1, 9), OreFishFarm.id("void"), null);
        });
        server(1000, (l, p) -> {
            TankBlockEntity big = tank(l, 6, G + 1, 9);
            add(l, big, Registry.DORADO.get(), Registry.DORADO.get(), Registry.IRONPAIMA.get(), Registry.IRONPAIMA.get(), Registry.OBSIDMARLIN.get(), Registry.OBSIDMARLIN.get(), Registry.CUPRUM_EEL.get(), Registry.CUPRUM_EEL.get(),
                    Registry.GLASS_EEL.get(), Registry.FUR_BEARING_TROUT.get(), Registry.STONEFISH.get(), Registry.STONEFISH.get(), Registry.MUDSKIPPER.get(), Registry.SANDSHARK.get(), Registry.RED_LAMPFISH.get(), Registry.RED_LAMPFISH.get(),
                    Registry.BARKACUDA.get(), Registry.LAZULIONFISH.get(), Registry.LAZULIONFISH.get(), Registry.LAZULIONFISH.get(), Registry.SLIME_SNAIL.get(), Registry.SLIME_SNAIL.get(), Items.COD, Items.SALMON, Items.TROPICAL_FISH);
            baby(l, big, Registry.DORADO.get(), Registry.IRONPAIMA.get(), Registry.LAZULIONFISH.get());
            add(l, tank(l, 1, G + 1, 9), Registry.OBSIDMARLIN.get(), Registry.ANGLOWFISH.get(), Registry.ANGLOWFISH.get(), Registry.DEBRIS_SNAIL.get());
            add(l, tank(l, 17, G + 1, 9), Registry.PEARL_EYE.get(), Registry.PEARL_EYE.get(), Registry.PEARL_EYE.get());
        });
        cam(10, G + 2.9, 0.6, 10, G + 2.1, 9, 80);
        shots("01_hall_wide", 5, 6000, 1500);
        cam(4.6, G + 2.6, 1.2, 10.6, G + 1.9, 9, 66);
        shots("02_hall_angle", 5, 2500, 1500);
        cam(10, G + 2.6, 4.4, 10, G + 2.45, 9, 62);
        shots("03_big_tank", 6, 2500, 1500);
        cam(8, G + 2.3, 6.6, 9.4, G + 2.1, 9.5, 60);
        shots("04_big_tank_close", 6, 2000, 1500);
        cam(4.2, G + 2.5, 5.6, 2, G + 1.8, 9.6, 50);
        shots("05_lava_tank", 5, 2000, 1500);
        cam(15.6, G + 2.5, 5.6, 18, G + 1.8, 9.6, 50);
        shots("06_void_tank", 5, 2000, 1500);
        server(0, (l, p) -> cmd(l, "time set 12900"));
        cam(15.4, G + 2.6, 1.2, 9.4, G + 1.9, 9, 66);
        shots("07_hall_dusk", 5, 3000, 1500);
        // the tank screen
        server(0, (l, p) -> {
            cmd(l, "time set 6000");
            p.teleportTo(l, 10, G + 1, 6, 0F, 0F);
            p.setGameMode(GameType.CREATIVE);
        });
        cam(10, G + 2.6, 5.2, 10, G + 2.45, 9, 62);
        server(1500, (l, p) -> {
            TankBlockEntity c = tank(l, 6, G + 1, 9);
            Platform.get().openMenu(p, c, c::writeMenu);
        });
        shots("08_tank_screen", 3, 2500, 1200);
        step(500, 1, () -> Minecraft.getInstance().player.closeContainer());
        server(500, (l, p) -> {
            p.getInventory().clearContent();
            p.setGameMode(GameType.SURVIVAL);
            Item[] fish = {Registry.DORADO.get(), Registry.IRONPAIMA.get(), Registry.CUPRUM_EEL.get(), Registry.LAZULIONFISH.get(), Registry.RED_LAMPFISH.get(), Registry.ANGLOWFISH.get(), Registry.PEARL_EYE.get(), Registry.STONEFISH.get(), Registry.BARKACUDA.get()};
            for (int i = 0; i < fish.length; i++) {
                ItemStack b = bucket(l, fish[i]);
                p.getInventory().setItem(9 + i, b);
            }
            ItemStack rod = new ItemStack(Items.FISHING_ROD);
            Tackle.set(rod, new ItemStack(Registry.PUFFLOATER.get()));
            Item[] bar = {Registry.FISH_TANK.get().asItem(), Registry.PIPE_TANK.get().asItem(), Registry.FISH_FOOD.get(), Registry.SQUID_SPINNER.get(), Registry.SHELL_SINKER.get(), Registry.OBSIDIAN_SINKER.get(), Registry.CHORUS_FLOAT.get(), Registry.CHARGE_HARVESTER.get()};
            for (int i = 0; i < bar.length; i++) p.getInventory().setItem(i, new ItemStack(bar[i], bar[i].getDefaultMaxStackSize() > 1 ? 16 : 1));
            p.getInventory().setItem(8, rod);
        });
        step(1500, 3, () -> Minecraft.getInstance().setScreen(new InventoryScreen(Minecraft.getInstance().player)));
        for (int i : new int[]{0, 1, 2, 3}) {
            step(500, 2, () -> mouseOn(9 + i));
            shots("09_fish_stats_" + i, 1, 800, 0);
        }
        step(500, 2, () -> mouseOn(44));
        shots("10_tackle_popup", 2, 2500, 500);
        step(500, 1, () -> Minecraft.getInstance().player.closeContainer());
    }

    private static void garden() {
        int X = 200;
        go("overworld", X + 3, G + 3, 0);
        server(5000, (l, p) -> {
            cmd(l, box(X - 3, G - 1, 5, X + 9, G - 1, 11, "stone_bricks"), box(X - 2, G - 1, 6, X + 8, G - 1, 10, "mossy_stone_bricks"), box(X - 1, G - 1, 7, X + 7, G - 1, 9, "stone_bricks"),
                    box(X + 2, G - 1, -4, X + 4, G - 1, 4, "dirt_path"));
            for (int[] t : new int[][]{{-6, 16}, {2, 19}, {11, 15}, {-12, 12}, {17, 18}, {7, 23}, {-9, 24}}) cmd(l, "place feature minecraft:" + (t[0] % 2 == 0 ? "oak" : "birch") + " " + (X + t[0]) + " " + G + " " + t[1]);
            for (int x = -5; x <= 11; x++) if (x % 5 != 0) cmd(l, set(X + x, G, 13, x % 3 == 0 ? "flowering_azalea_leaves[persistent=true]" : "azalea_leaves[persistent=true]"));
            for (int i = 0; i < 4; i++) cmd(l, "place feature minecraft:patch_grass " + (X - 8 + i * 7) + " " + G + " " + (i % 2 == 0 ? 3 : 12), "place feature minecraft:flower_plain " + (X - 7 + i * 6) + " " + G + " " + (i % 2 == 0 ? 11 : 2));
            for (int x : new int[]{X - 3, X + 9}) cmd(l, set(x, G, 5, "spruce_fence"), set(x, G + 1, 5, "spruce_fence"), set(x, G + 2, 5, "lantern"));
            cmd(l, set(X - 2, G, 6, "potted_oxeye_daisy"), set(X + 8, G, 7, "potted_azalea_bush"), set(X - 2, G, 9, "azalea"), set(X + 8, G, 9, "flowering_azalea"));
            // three high, then two, then one
            cmd(l, box(X, G, 7, X + 1, G + 2, 9, TANK), box(X + 2, G, 7, X + 4, G + 1, 9, TANK), box(X + 5, G, 7, X + 6, G, 9, TANK));
        });
        server(1500, (l, p) -> {
            TankBlockEntity t = tank(l, X, G, 7);
            add(l, t, Registry.DORADO.get(), Registry.DORADO.get(), Registry.IRONPAIMA.get(), Registry.CUPRUM_EEL.get(), Registry.LAZULIONFISH.get(), Registry.LAZULIONFISH.get(), Registry.FUR_BEARING_TROUT.get(), Registry.OBSIDMARLIN.get(),
                    Registry.RED_LAMPFISH.get(), Registry.SLIME_SNAIL.get(), Registry.STONEFISH.get(), Registry.SANDSHARK.get(), Items.TROPICAL_FISH, Registry.IRONPAIMA.get());
            baby(l, t, Registry.DORADO.get(), Registry.CUPRUM_EEL.get());
        });
        cam(X + 8.2, G + 2.7, 1.2, X + 3, G + 1.0, 8.4, 62);
        shots("11_garden", 5, 6000, 1500);
        cam(X - 2.2, G + 3.4, 1.8, X + 3, G + 1.0, 8, 62);
        shots("12_garden_left", 5, 2500, 1500);
        cam(X + 3.4, G + 1.7, 2.6, X + 3.4, G + 1.2, 8, 66);
        shots("13_garden_front", 5, 2500, 1500);
    }

    private static final int W = 400;

    private static void workshop() {
        go("overworld", W + 7, G + 3, 2);
        server(5000, (l, p) -> {
            cmd(l, box(W - 1, G - 1, -1, W + 16, G + 7, 9, "spruce_planks"), box(W, G, 0, W + 15, G + 6, 8, "air"), box(W, G - 1, 0, W + 15, G - 1, 8, "polished_andesite"),
                    box(W, G, 9, W + 15, G + 5, 9, "stone_bricks"), box(W, G + 6, 9, W + 15, G + 6, 9, "stripped_spruce_log[axis=x]"), box(W, G, 9, W + 15, G, 9, "deepslate_bricks"));
            for (int x : new int[]{0, 5, 10, 15}) cmd(l, box(W + x, G, 9, W + x, G + 6, 9, "stripped_spruce_log"), box(W + x, G + 6, 0, W + x, G + 6, 8, "stripped_spruce_log[axis=z]"));
            cmd(l, box(W, G, 7, W + 15, G, 8, "dark_oak_planks"), box(W, G, 6, W + 15, G, 6, "dark_oak_stairs[facing=south]"));
            cmd(l, box(W + 1, G + 1, 7, W + 3, G + 2, 8, TANK),
                    set(W + 6, G + 1, 7, "chest[facing=north]"), set(W + 10, G + 1, 7, "chest[facing=north]"), set(W + 13, G + 1, 7, "blast_furnace[facing=north]"),
                    // out of the aquarium's top, along the wall, down to each
                    box(W + 2, G + 4, 7, W + 13, G + 4, 7, PIPE), set(W + 2, G + 3, 7, PIPE), box(W + 6, G + 2, 7, W + 6, G + 3, 7, PIPE), box(W + 10, G + 2, 7, W + 10, G + 3, 7, PIPE), box(W + 13, G + 2, 7, W + 13, G + 3, 7, PIPE));
            cmd(l, set(W + 5, G + 1, 7, "potted_fern"), set(W + 8, G + 1, 7, "lantern"), set(W + 8, G + 1, 8, "barrel[facing=up]"), set(W + 12, G + 1, 8, "smithing_table"), set(W + 15, G + 1, 7, "barrel[facing=north]"), set(W + 15, G + 2, 7, "lantern"), set(W + 0, G + 1, 7, "barrel[facing=north]"), set(W + 0, G + 2, 7, "lantern"));
            for (int x : new int[]{4, 11}) cmd(l, set(W + x, G + 6, 4, "chain"), set(W + x, G + 5, 4, "lantern[hanging=true]"));
            for (int x = 0; x <= 15; x += 3) cmd(l, set(W + x, G + 5, 6, "light[level=14]"), set(W + x, G + 3, 2, "light[level=12]"));
        });
        server(1500, (l, p) -> {
            add(l, tank(l, W + 1, G + 1, 7), Registry.DORADO.get(), Registry.IRONPAIMA.get(), Registry.DORADO.get(), Registry.CUPRUM_EEL.get(), Registry.LAZULIONFISH.get(), Registry.STONEFISH.get());
            chest(l, W + 6, new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.GOLD_INGOT, 64), new ItemStack(Items.GOLD_INGOT, 64));
            chest(l, W + 10, new ItemStack(Items.RAW_IRON, 64), new ItemStack(Items.RAW_IRON, 64), new ItemStack(Items.DIAMOND, 64), new ItemStack(Items.DIAMOND, 64), new ItemStack(Items.COAL, 64));
            PipeNetworks nets = PipeNetworks.get(l);
            nets.flush();
            PipeNet n = nets.netAt(new BlockPos(W + 6, G + 4, 7));
            LINES.add("pipes: room for " + n.capacity() + " fish");
            for (int i = 0; i < 6; i++) n.addFish(l, bucket(l, Items.COD));
            try {
                name(n, W + 1, G + 1, 7, "Aquarium");
                name(n, W + 6, G + 1, 7, "Metals");
                name(n, W + 10, G + 1, 7, "Ores");
                name(n, W + 13, G + 1, 7, "Furnace");
                command(n, W + 1, W + 6, new ItemStack(Registry.GOLD_SCALE.get()), -1);
                command(n, W + 10, W + 13, new ItemStack(Items.RAW_IRON), 32);
                command(n, W + 6, W + 10, new ItemStack(Items.GOLD_INGOT), -1);
                command(n, W + 10, W + 6, new ItemStack(Items.DIAMOND), -1);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        });
        cam(W + 8, G + 3.0, 0.4, W + 7.8, G + 2.5, 7, 78);
        shots("14_pipes_wide", 8, 6000, 900);
        cam(W + 13.6, G + 4.4, 2.6, W + 7.5, G + 3.0, 7.4, 62);
        shots("15_pipes_angle", 8, 2500, 900);
        cam(W + 8.2, G + 4.3, 4.4, W + 8.0, G + 3.7, 7.5, 60);
        shots("16_pipes_close", 10, 2500, 700);
        server(0, (l, p) -> {
            p.setGameMode(GameType.CREATIVE);
            p.teleportTo(l, W + 8, G + 1, 4, 0F, 0F);
        });
        cam(W + 8.2, G + 3.4, 3.4, W + 8.0, G + 3.0, 7.5, 62);
        server(1500, (l, p) -> PipeMenu.open(p, PipeNetworks.get(l).netAt(new BlockPos(W + 6, G + 4, 7)), new BlockPos(W + 6, G + 4, 7)));
        shots("17_pipe_screen", 3, 2500, 1200);
        step(500, 1, () -> Minecraft.getInstance().player.closeContainer());
    }

    private static void chest(ServerLevel l, int x, ItemStack... items) {
        ChestBlockEntity c = (ChestBlockEntity) l.getBlockEntity(new BlockPos(x, G + 1, 7));
        for (int i = 0; i < items.length; i++) c.setItem(i, items[i]);
    }

    private static Object field(Object o, String name) throws ReflectiveOperationException {
        var f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    private static void put(Object o, String name, Object value) throws ReflectiveOperationException {
        var f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(o, value);
    }

    /** The network's endpoint whose block is at x (an aquarium: any of its blocks from there on). */
    private static Object endpoint(PipeNet n, int x) throws ReflectiveOperationException {
        for (Object e : (List<?>) field(n, "endpoints")) {
            for (Object a : (List<?>) field(e, "access")) {
                long[] v = (long[]) a;
                int px = BlockPos.of(v[0]).relative(Direction.from3DDataValue((int) v[1])).getX();
                if (px == x || x == W + 1 && px <= W + 3) return e;
            }
        }
        throw new IllegalStateException("no inventory at " + x);
    }

    private static void name(PipeNet n, int x, int y, int z, String name) throws ReflectiveOperationException {
        put(endpoint(n, x), "name", name);
    }

    @SuppressWarnings("unchecked")
    private static void command(PipeNet n, int from, int to, ItemStack item, int keep) throws ReflectiveOperationException {
        PipeNet.Command c = new PipeNet.Command();
        put(c, "from", field(endpoint(n, from), "id"));
        put(c, "to", field(endpoint(n, to), "id"));
        put(c, "filter", item);
        put(c, "keep", keep);
        put(c, "on", true);
        ((List<Object>) field(n, "commands")).add(c);
    }

    private static void power() {
        int X = 400, Z = 60;
        go("overworld", X + 4, G + 2, Z + 1);
        server(5000, (l, p) -> {
            cmd(l, box(X - 1, G - 1, Z - 1, X + 9, G + 5, Z + 6, "deepslate_bricks"), box(X, G, Z, X + 8, G + 4, Z + 5, "air"), box(X, G - 1, Z, X + 8, G - 1, Z + 5, "polished_deepslate"),
                    box(X, G, Z + 6, X + 8, G + 4, Z + 6, "waxed_cut_copper"), box(X, G, Z + 4, X + 8, G, Z + 5, "waxed_copper_block"), box(X, G, Z + 3, X + 8, G, Z + 3, "waxed_cut_copper_stairs[facing=south]"));
            for (int x : new int[]{0, 8}) cmd(l, box(X + x, G, Z + 6, X + x, G + 4, Z + 6, "waxed_oxidized_copper"), set(X + x, G + 1, Z + 5, "waxed_copper_bulb[lit=true]"), set(X + x, G + 2, Z + 5, "lightning_rod[facing=up]"));
            for (int x : new int[]{2, 6}) cmd(l, set(X + x, G + 3, Z + 6, "waxed_copper_bulb[lit=true]"));
            cmd(l, box(X + 3, G + 1, Z + 4, X + 5, G + 1, Z + 5, TANK), box(X + 3, G + 2, Z + 5, X + 5, G + 2, Z + 5, "air"), box(X, G + 4, Z + 2, X + 8, G + 4, Z + 2, "light[level=12]"));
        });
        server(1500, (l, p) -> {
            Aquarium.convert(l, tank(l, X + 4, G + 1, Z + 4), null, TankRole.POWER);
            Aquarium.placeCoil(l, new BlockPos(X + 4, G + 1, Z + 4));
            add(l, tank(l, X + 4, G + 1, Z + 4), Registry.CUPRUM_EEL.get(), Registry.CUPRUM_EEL.get(), Registry.CUPRUM_EEL.get());
        });
        cam(X + 5.9, G + 2.5, Z + 1.1, X + 4.4, G + 1.45, Z + 4.8, 56);
        shots("18_power_tank", 6, 5000, 1500);
    }

    private static void shelf() {
        int X = 600, Z = 20;
        Item[] fish = {Registry.DORADO.get(), Registry.IRONPAIMA.get(), Registry.CUPRUM_EEL.get(), Registry.LAZULIONFISH.get(),
                Registry.RED_LAMPFISH.get(), Registry.OBSIDMARLIN.get(), Registry.STONEFISH.get(), Registry.GLASS_EEL.get(),
                Registry.SANDSHARK.get(), Registry.MUDSKIPPER.get(), Registry.BARKACUDA.get(), Registry.FUR_BEARING_TROUT.get(),
                Registry.SLIME_SNAIL.get(), Registry.DEBRIS_SNAIL.get(), Registry.ANGLOWFISH.get(), Registry.PEARL_EYE.get()};
        go("overworld", X + 7, G + 5, 6);
        server(5000, (l, p) -> {
            // four by four: openings two wide and one high, seen from the north; the first fish is at the left (east)
            cmd(l, box(X - 6, G - 1, Z, X + 18, G + 11, Z + 2, "dark_oak_planks"), box(X - 6, G, Z + 1, X + 18, G + 11, Z + 1, "cyan_concrete_powder"));
            for (int i = 0; i < 16; i++) {
                int x = X + 10 - (i % 4) * 3, y = G + 7 - (i / 4) * 2;
                cmd(l, box(x, y, Z, x + 1, y, Z, LIGHT));
                Entity e = FishBucketItem.release(l, bucket(l, fish[i]), new BlockPos(x, y, Z));
                if (!(e instanceof Mob m)) {
                    LINES.add("FAIL no mob for " + fish[i]);
                    continue;
                }
                m.setNoAi(true);
                m.setNoGravity(true);
                m.setInvulnerable(true);
                m.setPersistenceRequired();
                m.moveTo(x + 1, y + Math.max(0.02, 0.5 - m.getBbHeight() / 2), Z + 0.45, -112F, 0F);
                m.yBodyRot = m.yHeadRot = -112F;
                int id = m.getId();
                Minecraft.getInstance().execute(() -> SHELF.add(id));
                cmd(l, "summon text_display " + (x + 1) + " " + (y - 0.72) + " " + (Z - 0.02) + " {text:'{\"translate\":\"" + fish[i].getDescriptionId() + "\"}',Rotation:[180f,0f],background:0,shadow:1b,brightness:{sky:15,block:15},"
                        + "transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[1.3f,1.3f,1.3f]}}");
            }
        });
        cam(X + 6.5, G + 4.05, Z - 13.2, X + 6.5, G + 4.05, Z, 38);
        shots("19_all_fish", 6, 6000, 700);
        step(0, 0, SHELF::clear);
    }

    /** A cast by the player, then a fish on its way out to them, frozen in the air. */
    private static void castAndCatch(String shot, Item tackle, Item fish, int ticksIn) {
        server(1500, (l, p) -> {
            ItemStack rod = new ItemStack(Items.FISHING_ROD);
            Tackle.set(rod, new ItemStack(tackle));
            p.getInventory().clearContent();
            p.getInventory().selected = 0;
            p.setItemInHand(InteractionHand.MAIN_HAND, rod);
            p.inventoryMenu.broadcastChanges();
        });
        server(1000, (l, p) -> p.gameMode.useItem(p, l, p.getMainHandItem(), InteractionHand.MAIN_HAND));
        server(5000, (l, p) -> {
            LINES.add(shot + " bobber " + (p.fishing == null ? "gone" : p.fishing.getClass().getSimpleName() + " at " + p.fishing.position()) + " player " + p.position());
        });
        shots(shot + "_waiting", 2, 1500, 800);
        server(300, (l, p) -> {
            if (p.fishing == null) return;
            ItemStack f = new ItemStack(fish);
            FishGenes.ensure(f, l.random);
            Vec3 from = p.fishing.position().add(0, 0.3, 0);
            LINES.add(shot + " fling " + LiveCatch.fling(l, f, from, p.position()));
            later(l, ticksIn, () -> cmd(l, "tick freeze"));
        });
        shots(shot + "_catch", 2, 3000, 400);
        server(0, (l, p) -> cmd(l, "tick unfreeze"));
        server(3000, (l, p) -> {
            if (p.fishing != null) p.fishing.discard();
        });
    }

    private static void pond() {
        int X = 800;
        go("overworld", X, G + 3, 0);
        server(5000, (l, p) -> {
            for (int z = 2; z <= 16; z++) {
                int half = (int) Math.round(Math.sqrt(Math.max(0, 1 - Math.pow((z - 9) / 7.6, 2))) * 10);
                cmd(l, box(X - half, G - 2, z, X + half, G - 1, z, "water"), box(X - half, G - 3, z, X + half, G - 3, z, "sand"));
            }
            for (int[] t : new int[][]{{-9, 20}, {-3, 22}, {4, 20}, {10, 21}, {15, 14}, {-15, 13}, {17, 6}, {-14, 5}, {0, 27}, {-20, 19}, {21, 20}}) cmd(l, "place feature minecraft:" + ((t[0] & 1) == 0 ? "birch" : "oak") + " " + (X + t[0]) + " " + G + " " + t[1]);
            for (int i = 0; i < 5; i++) cmd(l, "place feature minecraft:patch_grass " + (X - 14 + i * 7) + " " + G + " " + (i % 2 == 0 ? 18 : 1), "place feature minecraft:flower_plain " + (X - 11 + i * 6) + " " + G + " " + (i % 2 == 0 ? 0 : 19));
            for (int[] t : new int[][]{{-6, 7}, {-5, 11}, {4, 14}, {6, 12}, {-3, 14}, {7, 8}}) cmd(l, set(X + t[0], G, t[1], "lily_pad"));
            for (int[] t : new int[][]{{-7, 5}, {-4, 9}, {3, 9}, {5, 6}, {0, 12}, {-2, 7}}) cmd(l, set(X + t[0], G - 2, t[1], "seagrass"));
            cmd(l, box(X - 1, G - 1, 0, X + 1, G - 1, 5, "spruce_planks"), set(X - 1, G, 5, "spruce_fence"), set(X + 1, G, 5, "spruce_fence"), set(X + 1, G + 1, 5, "lantern"), set(X - 1, G, 2, "barrel[facing=up]"), set(X - 1, G + 1, 2, "potted_cornflower"));
            cmd(l, set(X + 1, G, 2, TANK));
            p.teleportTo(l, X + 0.5, G, 4.6, 12F, 2F);
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        });
        server(1000, (l, p) -> add(l, tank(l, X + 1, G, 2), Registry.IRONPAIMA.get()));
        cam(X + 5.4, G + 2.4, 2.6, X - 0.4, G + 0.8, 8.2, 66);
        castAndCatch("20_pond", Registry.PUFFLOATER.get(), Registry.CUPRUM_EEL.get(), 9);
    }

    private static void nether() {
        server(0, (l, p) -> {
            ServerLevel n = l.getServer().getLevel(Level.NETHER);
            p.setGameMode(GameType.SPECTATOR);
            BlockPos best = null;
            double score = -1;
            for (int x = -160; x <= 160; x += 16) for (int z = -160; z <= 160; z += 16) {
                BlockPos c = new BlockPos(x, 31, z);
                if (!open(n, c, 10)) continue;
                double land = 0; // something to see behind the lava: ground above it, 14 to 34 blocks to the south
                for (int dx = -24; dx <= 24; dx += 6) for (int dz = 14; dz <= 34; dz += 5) for (int y = 33; y <= 48; y += 5) if (!n.getBlockState(c.offset(dx, y - 31, dz)).isAir()) land++;
                if (land > score && land < 70) {
                    score = land;
                    best = c;
                }
            }
            LINES.add("nether spot " + best + " score " + score);
            if (best == null) best = new BlockPos(0, 31, 0);
            int x = best.getX(), z = best.getZ();
            cmd(n, box(x - 2, 31, z - 7, x + 2, 31, z - 2, "polished_blackstone_bricks"), box(x - 1, 32, z - 6, x + 1, 32, z - 3, "air"), box(x - 1, 32, z - 7, x + 1, 32, z - 2, "crimson_slab[type=bottom]"),
                    set(x - 2, 32, z - 2, "crimson_fence"), set(x - 2, 33, z - 2, "soul_lantern"), set(x + 2, 32, z - 2, "crimson_fence"), set(x + 2, 33, z - 2, "lantern"), set(x - 2, 32, z - 5, "potted_crimson_fungus"), set(x + 2, 32, z - 6, "gilded_blackstone"),
                    set(x, 35, z - 1, "light[level=15]"), set(x + 3, 34, z - 4, "light[level=15]"));
            p.teleportTo(n, x + 0.5, 32.5, z - 2.2, 8F, 0F);
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            Minecraft.getInstance().execute(() -> camNow(x + 5.6, 34.8, z - 4.6, x - 0.4, 32.9, z + 1.6, 66));
        });
        step(9000, 10, () -> {});
        castAndCatch("21_lava", Registry.OBSIDIAN_SINKER.get(), Registry.ANGLOWFISH.get(), 9);
    }

    private static boolean open(ServerLevel n, BlockPos c, int r) {
        for (int dx = -r; dx <= r; dx += 2) for (int dz = -r; dz <= r; dz += 2) {
            if (!n.getBlockState(c.offset(dx, 0, dz)).is(Blocks.LAVA)) return false;
            for (int y = 1; y <= 9; y += 2) if (!n.getBlockState(c.offset(dx, y, dz)).isAir()) return false;
        }
        return true;
    }

    private static void end() {
        server(0, (l, p) -> {
            ServerLevel e = l.getServer().getLevel(Level.END);
            p.setGameMode(GameType.SPECTATOR);
            BlockPos best = null;
            double score = -1;
            // an island's edge with open void to the south and more islands further off
            for (int x = 1000; x <= 1400 && score < 40; x += 8) for (int z = -120; z <= 120; z += 4) {
                int h = e.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                if (h < 40) continue;
                boolean edge = true;
                for (int d = 3; d <= 16 && edge; d += 2) for (int s = -4; s <= 4; s += 4) if (e.getHeight(Heightmap.Types.MOTION_BLOCKING, x + s, z + d) > e.getMinBuildHeight()) edge = false;
                if (!edge) continue;
                double land = 0;
                for (int dx = -40; dx <= 40; dx += 8) for (int dz = 20; dz <= 60; dz += 8) if (e.getHeight(Heightmap.Types.MOTION_BLOCKING, x + dx, z + dz) > e.getMinBuildHeight()) land++;
                if (land > score) {
                    score = land;
                    best = new BlockPos(x, h, z);
                }
            }
            LINES.add("end spot " + best + " score " + score);
            if (best == null) best = new BlockPos(1000, 60, 0);
            int x = best.getX(), y = best.getY(), z = best.getZ();
            cmd(e, box(x - 1, y - 1, z - 3, x + 1, y - 1, z + 2, "purpur_block"), box(x - 1, y, z - 3, x + 1, y + 3, z + 2, "air"), set(x - 1, y, z + 2, "end_rod[facing=up]"), set(x + 1, y, z + 2, "end_rod[facing=up]"),
                    "place feature minecraft:chorus_plant " + (x - 4) + " " + e.getHeight(Heightmap.Types.MOTION_BLOCKING, x - 4, z - 3) + " " + (z - 3));
            cmd(e, set(x + 2, y + 2, z, "light[level=15]"), set(x, y + 3, z + 3, "light[level=15]"), set(x, y - 2, z + 5, "light[level=15]"));
            p.teleportTo(e, x + 0.5, y, z + 1.8, 5F, 10F);
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            Minecraft.getInstance().execute(() -> camNow(x + 6.0, y + 2.9, z - 0.8, x - 0.6, y - 0.4, z + 5.2, 70));
        });
        step(9000, 10, () -> {});
        castAndCatch("22_void", Registry.CHORUS_FLOAT.get(), Registry.PEARL_EYE.get(), 9);
    }

    /** Puts the real mouse on a slot of the open screen. */
    private static void mouseOn(int index) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof AbstractContainerScreen<?> s)) {
            LINES.add("FAIL no screen for the mouse");
            return;
        }
        Slot slot = s.getMenu().slots.get(index);
        double k = mc.getWindow().getScreenWidth() / (double) mc.getWindow().getGuiScaledWidth();
        var cp = ClientPlatform.get();
        try {
            for (String n : new String[]{"xpos", "ypos"}) {
                var f = net.minecraft.client.MouseHandler.class.getDeclaredField(n);
                f.setAccessible(true);
                f.setDouble(mc.mouseHandler, (n.equals("xpos") ? cp.guiLeft(s) + slot.x + 8 : cp.guiTop(s) + slot.y + 8) * k);
            }
        } catch (ReflectiveOperationException e) {
            LINES.add("FAIL " + e);
        }
    }
}
