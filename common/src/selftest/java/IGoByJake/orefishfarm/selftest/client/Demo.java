package IGoByJake.orefishfarm.selftest.client;

import IGoByJake.orefishfarm.FishBucketItem;
import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.block.Aquarium;
import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.block.TankRole;
import IGoByJake.orefishfarm.data.FishGenes;
import IGoByJake.orefishfarm.pipe.PipeMenu;
import IGoByJake.orefishfarm.pipe.PipeNet;
import IGoByJake.orefishfarm.pipe.PipeNetworks;
import IGoByJake.orefishfarm.pipe.PipePackets;
import IGoByJake.orefishfarm.platform.Platform;
import IGoByJake.orefishfarm.tackle.Tackle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Build-only: opens the self-test's world in a real client, builds a scene (tanks, pipes with a hauling cod, fish
 * mobs, items), opens the screens and saves pictures of each. Run with {@code -Dorefishfarm.demo=true}.
 */
public final class Demo {
    private static final boolean ON = System.getProperty("orefishfarm.demo") != null;
    private static final int Y = 41;
    private static final BlockPos TANK = new BlockPos(3, Y, 9), CHEST_A = new BlockPos(1, Y, 5), CHEST_B = new BlockPos(8, Y, 5);
    private static final List<String> LINES = new ArrayList<>();
    private static int ticks;
    private static ItemStack tooltip = ItemStack.EMPTY;

    private Demo() {}

    /** Every client tick (each loader calls this). */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (!ON || mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (end >= 0) {
            last(mc, end++);
            return;
        }
        int t = ticks++;
        try {
            step(mc, t);
        } catch (Throwable e) {
            java.io.StringWriter w = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(w));
            LINES.add("FAIL step " + t + ": " + w);
            finish(mc);
        }
    }

    private static final int[] ROD_AT = {8, 20, 40}; // hotbar, rows, off hand

    /** Clips a piece onto a rod in each part of the creative screen's Inventory tab, as a click on the popup's slot does. */
    private static void clipInCreative(Minecraft mc) {
        try {
            for (int at : ROD_AT) {
                var s = new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), false);
                mc.gui.setScreen(s);
                for (var tab : net.minecraft.world.item.CreativeModeTabs.allTabs()) if (tab.getType() == net.minecraft.world.item.CreativeModeTab.Type.INVENTORY) {
                    var m = s.getClass().getDeclaredMethod("selectTab", net.minecraft.world.item.CreativeModeTab.class);
                    m.setAccessible(true);
                    m.invoke(s, tab);
                }
                ItemStack rod = mc.player.getInventory().getItem(at);
                net.minecraft.world.inventory.Slot slot = null;
                for (var x : s.getMenu().slots) if (x.getItem() == rod && !rod.isEmpty()) slot = x;
                if (slot == null) {
                    LINES.add("FAIL no rod in the creative screen for inventory slot " + at);
                    continue;
                }
                s.getMenu().setCarried(new ItemStack(Registry.PUFFLOATER.get()));
                Object[][] popup = {{"target", slot}, {"screen", s}, {"fadeStart", -1L}, {"bx", 0}, {"by", 0}, {"bw", 100}, {"bh", 100}, {"sx", 10}, {"sy", 10}, {"pages", 1}};
                for (Object[] f : popup) {
                    var field = IGoByJake.orefishfarm.client.TackleBubble.class.getDeclaredField((String) f[0]);
                    field.setAccessible(true);
                    field.set(null, f[1]);
                }
                IGoByJake.orefishfarm.client.TackleBubble.click(s, 15, 15);
                boolean on = IGoByJake.orefishfarm.tackle.Tackle.get(mc.player.getInventory().getItem(at)).is(Registry.PUFFLOATER.get());
                LINES.add((on && s.getMenu().getCarried().isEmpty() ? "PASS" : "FAIL") + " tackle clipped on in creative, inventory slot " + at);
                mc.player.closeContainer();
            }
        } catch (ReflectiveOperationException e) {
            LINES.add("FAIL " + e);
        }
    }

    private static void clippedOnServer(net.minecraft.server.level.ServerPlayer p) {
        for (int at : ROD_AT) LINES.add((IGoByJake.orefishfarm.tackle.Tackle.get(p.getInventory().getItem(at)).is(Registry.PUFFLOATER.get()) ? "PASS" : "FAIL") + " the server has it too, inventory slot " + at);
    }

    private static int end = -1;

    /** After everything else: tackle in the creative inventory. */
    private static void last(Minecraft mc, int t) {
        var server = mc.getSingleplayerServer();
        if (t == 0) server.execute(() -> {
            var p = server.getPlayerList().getPlayers().get(0);
            p.closeContainer();
            p.setGameMode(GameType.CREATIVE);
            for (int at : ROD_AT) p.getInventory().setItem(at, new ItemStack(Items.FISHING_ROD));
        });
        if (t == 20) clipInCreative(mc);
        if (t == 35) server.execute(() -> clippedOnServer(server.getPlayerList().getPlayers().get(0)));
        if (t >= 45) strengths(mc, t - 45);
    }

    /** Eye before and after a step inside one block, and where it looks: past a joint of the pipe each time. */
    private static final double[][] STEPS = {
            {21.1, 0.5, 9.2, 21.6, 0.5, 9.2, 0, 0}, {21.1, 1.9, 10.5, 21.6, 1.9, 10.5, 0, 90}, {25.5, 1.1, 9.2, 25.5, 1.6, 9.2, 0, 0},
            {30.1, 1.9, 10.1, 30.6, 1.9, 10.6, 0, 90}, {36.1, -0.9, 10.1, 36.6, -0.9, 10.6, 0, -90}, {41.1, 1.3, 9.1, 41.6, 1.3, 9.1, 0, 38}};

    /** Stand still, step aside without leaving the block, and look: the pipe has to look as it does when it is drawn anew. */
    private static void pipes(Minecraft mc, int t) {
        var server = mc.getSingleplayerServer();
        int k = (t - 20) / 40, at = (t - 20) % 40;
        if (t == 0) server.execute(() -> {
            ServerLevel l = server.overworld();
            var pipe = Registry.PIPE_TANK.get().defaultBlockState();
            for (int[] b : new int[][]{{20, 0, 10}, {21, 0, 10}, {22, 0, 10}, {25, 0, 10}, {25, 1, 10}, {25, 2, 10}, {30, 0, 10}, {31, 0, 10}, {30, 0, 11}, {35, 0, 10}, {36, 0, 10}, {37, 0, 10}, {36, 0, 9}, {36, 0, 11}, {41, 0, 10}, {42, 0, 10}})
                l.setBlockAndUpdate(new BlockPos(b[0], FAR + b[1], b[2]), pipe);
            l.setBlockAndUpdate(new BlockPos(40, FAR, 10), Blocks.BARREL.defaultBlockState());
            l.setBlockAndUpdate(new BlockPos(43, FAR, 10), Registry.FISH_TANK.get().defaultBlockState());
            var p = server.getPlayerList().getPlayers().get(0);
            p.getInventory().clearContent();
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        });
        if (t < 20) return;
        if (k >= STEPS.length) {
            finish(mc);
            return;
        }
        double[] s = STEPS[k];
        int from = at == 0 ? 0 : at == 14 ? 3 : -1;
        if (from >= 0) server.execute(() -> {
            var p = server.getPlayerList().getPlayers().get(0);
            p.teleportTo(server.overworld(), s[from], FAR + s[from + 1] - p.getEyeHeight(), s[from + 2], java.util.Set.of(), (float) s[6], (float) s[7], true);
        });
        if (at == 22) shot(mc, "25_pipe_" + k + "_after_a_step");
        if (at == 24 || at == 26) server.execute(() -> server.overworld().setBlockAndUpdate(new BlockPos((int) s[0], FAR + 7, 15), (at == 24 ? Blocks.STONE : Blocks.AIR).defaultBlockState()));
        if (at == 36) shot(mc, "25_pipe_" + k + "_drawn_anew");
    }

    private static final int[] SOLID = {0, 35, 25};
    private static final double[][] VIEWS = {{4.5, 1, 4.8, 0, 8}, {11.5, 0.2, 6.6, 0, 22}, {13.5, 0.2, 6.6, 0, 22}, {15.5, 0.2, 6.6, 0, 22}};

    private static void strengths(Minecraft mc, int t) {
        int k = t / 200, at = t % 200, v = at / 40;
        if (k >= SOLID.length) {
            finish(mc);
            return;
        }
        if (at == 0) try {
            String[] names = {"WATER", "LAVA", "VOID"};
            int[][] how = {{0xBF, 0x68, 0xFF}, {0x59, 0x59, 0x59}, {0x59, 0x40, 0x59}};
            for (int n = 0; n < 3; n++) {
                var f = IGoByJake.orefishfarm.client.TankExtrasModel.class.getDeclaredField(names[n]);
                f.setAccessible(true);
                f.setInt(null, how[k][n]);
            }
            mc.player.getInventory().clearContent();
            IGoByJake.orefishfarm.client.TankExtrasModel.clearCache();
            mc.levelExtractor.allChanged();
        } catch (ReflectiveOperationException e) {
            LINES.add("FAIL " + e);
        }
        if (v >= VIEWS.length) return;
        double[] e = VIEWS[v];
        var server = mc.getSingleplayerServer();
        if (at % 40 == 2) server.execute(() -> {
            var p = server.getPlayerList().getPlayers().get(0);
            p.getInventory().clearContent();
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.teleportTo(server.overworld(), e[0], e[1] == 1000 ? HIGH + 0.2 : Y + e[1], e[2], java.util.Set.of(), (float) e[3], (float) e[4], true);
        });
        if (at % 40 == 38) shot(mc, "30_water_" + SOLID[k] + "_" + v);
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
        switch (t) {
            case 1 -> run.accept((l, p) -> {
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                p.teleportTo(l, 6.5, Y + 0.5, -0.5, java.util.Set.of(), 0F, 12F, true);
                l.getServer().getCommands().performPrefixedCommand(l.getServer().createCommandSourceStack(), "time set 6000");
                l.getServer().getCommands().performPrefixedCommand(l.getServer().createCommandSourceStack(), "weather clear 5000s");
            });
            case 40 -> run.accept(Demo::build);
            case 60 -> run.accept(Demo::fill);
            case 160 -> shot(mc, "01_scene");
            case 165 -> run.accept((l, p) -> p.teleportTo(l, 4.5, Y + 1, 4.8, java.util.Set.of(), 0F, 8F, true));
            case 200 -> shot(mc, "02_tank_close");
            case 205 -> run.accept((l, p) -> p.teleportTo(l, 11.5, Y + 0.5, 5.0, java.util.Set.of(), 0F, 10F, true));
            case 240 -> shot(mc, "03_lava_void_power_tanks");
            case 245 -> run.accept((l, p) -> p.teleportTo(l, 4.5, Y + 0.4, 2.2, java.util.Set.of(), 0F, 25F, true));
            case 280 -> shot(mc, "04_pipes");
            case 283 -> run.accept((l, p) -> p.teleportTo(l, 4.5, Y + 0.4, 6.5, java.util.Set.of(), 0F, 10F, true));
            case 284 -> {
                models();
                varieties();
            }
            case 285 -> run.accept((l, p) -> {
                if (l.getBlockEntity(TANK) instanceof TankBlockEntity b) {
                    TankBlockEntity c = b.controllerOrSelf();
                    Platform.get().openMenu(p, c, c::writeMenu);
                }
            });
            case 310 -> shot(mc, "05_tank_screen");
            case 311 -> { // a fish picked up by hand dies, and its soul floats off
                var g = (net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) mc.gui.screen();
                var slot = g.getMenu().slots.get(0);
                var cp = IGoByJake.orefishfarm.platform.ClientPlatform.get();
                click(mc, cp.guiLeft(g) + slot.x + 8, cp.guiTop(g) + slot.y + 8);
                LINES.add((!slot.hasItem() && g.getMenu().getCarried().is(Registry.IRONPAIMA.get()) ? "PASS" : "FAIL") + " a fish taken out by hand is a dead one: " + g.getMenu().getCarried());
            }
            case 314 -> shot(mc, "05b_soul_screen");
            case 315 -> run.accept((l, p) -> {
                PipeNet n = PipeNetworks.get(l).netAt(new BlockPos(3, Y, 5));
                LINES.add((n != null ? "PASS" : "FAIL") + " pipe network");
                if (n != null) PipeMenu.open(p, n, new BlockPos(3, Y, 5));
            });
            case 330 -> edit(mc, PipePackets.ADD, 0, 0, ItemStack.EMPTY);
            case 340 -> edit(mc, PipePackets.FILTER, 0, 0, new ItemStack(Items.IRON_INGOT));
            case 350, 360, 370 -> {
                // from chest A to chest B: step each side until it names the right one
                if (mc.player.containerMenu instanceof PipeMenu m && !m.commands.isEmpty()) {
                    if (!at(m, m.commands.get(0).from(), CHEST_A)) edit(mc, PipePackets.FROM, 0, 1, ItemStack.EMPTY);
                    if (!at(m, m.commands.get(0).to(), CHEST_B)) edit(mc, PipePackets.TO, 0, 1, ItemStack.EMPTY);
                }
            }
            case 380 -> edit(mc, PipePackets.TOGGLE, 0, 0, ItemStack.EMPTY); // new commands start off
            case 400 -> shot(mc, "06_pipe_screen");
            case 405 -> {
                mc.player.closeContainer();
                run.accept((l, p) -> p.teleportTo(l, 4.5, Y + 0.4, 2.2, java.util.Set.of(), 0F, 25F, true));
            }
            case 410 -> shot(mc, "07a_pipes_hauling");
            case 417 -> shot(mc, "07b_pipes_hauling");
            case 424 -> shot(mc, "07c_pipes_hauling");
            case 430 -> shot(mc, "07_pipes_hauling");
            case 435 -> {
                run.accept((l, p) -> p.setGameMode(GameType.SURVIVAL));
                tooltip = mc.player.getInventory().getItem(2);
            }
            case 445 -> mc.gui.setScreen(new InventoryScreen(mc.player));
            case 470 -> shot(mc, "08_inventory_fish_tooltip");
            case 475 -> tooltip = mc.player.getInventory().getItem(8);
            case 485 -> shot(mc, "09_inventory_rod_tooltip");
            // 1.10.0: the new fish, on a floor of their own high above the rest
            case 490 -> {
                tooltip = ItemStack.EMPTY;
                mc.player.closeContainer();
                run.accept((l, p) -> {
                    p.setGameMode(GameType.CREATIVE);
                    p.getAbilities().flying = true;
                    p.onUpdateAbilities();
                    p.getInventory().setItem(0, ItemStack.EMPTY);
                    p.teleportTo(l, 5.0, HIGH + 0.2, 4.4, java.util.Set.of(), 0F, 12F, true);
                    newFish(l);
                });
            }
            case 600 -> shot(mc, "10_new_fish");
            case 602 -> run.accept((l, p) -> p.teleportTo(l, 2.0, HIGH + 0.3, 8.3, java.util.Set.of(), 0F, 40F, true));
            case 640 -> shot(mc, "11_slime_snails");
            case 642 -> run.accept((l, p) -> p.teleportTo(l, 5.5, HIGH + 0.3, 8.3, java.util.Set.of(), 0F, 40F, true));
            case 655 -> shot(mc, "12_debris_snail");
            case 657 -> run.accept((l, p) -> p.teleportTo(l, 8.5, HIGH + 0.3, 8.3, java.util.Set.of(), 0F, 40F, true));
            case 670 -> shot(mc, "13_new_fish_tank");
            case 671 -> run.accept((l, p) -> p.setGameMode(GameType.SURVIVAL));
            case 677 -> {
                int n = Tackle.bonusesOf(new ItemStack(Registry.SHELL_SINKER.get())).size(), f = IGoByJake.orefishfarm.data.FishData.allFish().size();
                LINES.add((n >= 3 && f >= 10 ? "PASS" : "FAIL") + " tackle and fish data are there in singleplayer (" + n + " Shell Sinker fish, " + f + " fish)");
            }
            case 678 -> {
                manyFish();
                mc.gui.setScreen(new InventoryScreen(mc.player));
                ItemStack rod = mc.player.getInventory().getItem(8);
                Tackle.set(rod, new ItemStack(Registry.SHELL_SINKER.get()));
                bubble = true;
            }
            case 690 -> shot(mc, "14_tackle_popup");
            case 691 -> LINES.add((IGoByJake.orefishfarm.client.TackleBubble.scroll(mc.gui.screen(), rodX, rodY - 30, -1) ? "PASS" : "FAIL") + " mouse wheel over the popup turns the page");
            case 698 -> {
                shot(mc, "15_tackle_popup_page_2");
                bubble = false;
                mc.player.closeContainer();
            }
            case 700 -> run.accept((l, p) -> {
                int moved = l.getBlockEntity(CHEST_B) instanceof ChestBlockEntity c ? c.countItem(Items.IRON_INGOT) : -1;
                LINES.add((moved > 0 ? "PASS" : "FAIL") + " cod hauled iron to the other chest (" + moved + ")");
            });
            // since 26.1 the glass and the water behind it are sorted by Minecraft: looked at from where that goes wrong first
            case 702 -> run.accept((l, p) -> {
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                for (int x = 4; x <= 5; x++) for (int y = 4; y <= 5; y++) l.setBlockAndUpdate(new BlockPos(x, HIGH + y, 10), Registry.FISH_TANK.get().defaultBlockState());
                for (int x = 8; x <= 14; x++) l.setBlockAndUpdate(new BlockPos(x, HIGH + 4, 10), Registry.PIPE_TANK.get().defaultBlockState());
                for (int y = 5; y <= 7; y++) l.setBlockAndUpdate(new BlockPos(11, HIGH + y, 10), Registry.PIPE_TANK.get().defaultBlockState());
                p.teleportTo(l, 5.0, HIGH + 0.4, 8.9, java.util.Set.of(), 0F, -72F, true);
            });
            case 730 -> shot(mc, "16_tank_from_below");
            case 731 -> run.accept((l, p) -> p.teleportTo(l, 2.6, HIGH + 3.4, 9.6, java.util.Set.of(), -78F, 0F, true));
            case 750 -> shot(mc, "17_tank_along_the_glass");
            case 751 -> run.accept((l, p) -> p.teleportTo(l, 7.2, HIGH + 3.1, 9.4, java.util.Set.of(), -78F, 4F, true));
            case 770 -> shot(mc, "18_pipe_along_the_glass");
            case 771 -> run.accept((l, p) -> p.teleportTo(l, 11.5, HIGH + 1.2, 8.6, java.util.Set.of(), 0F, -62F, true));
            case 790 -> shot(mc, "19_pipe_from_below");
            case 791 -> run.accept((l, p) -> p.teleportTo(l, 5.0, HIGH + 5.6, 8.8, java.util.Set.of(), 0F, 60F, true));
            case 810 -> shot(mc, "20_tank_from_above");
            // the real mouse on a fish slot: the lines the tank's and the pipes' screens add to a fish's tooltip
            case 815 -> run.accept((l, p) -> p.teleportTo(l, 4.5, Y + 0.4, 6.5, java.util.Set.of(), 0F, 10F, true));
            case 817 -> run.accept((l, p) -> {
                TankBlockEntity c = tank(l, TANK);
                LINES.add((c.insertFishAnywhere(bucket(l, Registry.PEARL_EYE.get())) ? "PASS" : "FAIL") + " a void fish in the water tank");
                Platform.get().openMenu(p, c, c::writeMenu);
            });
            case 839 -> {
                if (mc.player.containerMenu instanceof IGoByJake.orefishfarm.menu.AquariumMenu m) for (var x : m.slots) if (x instanceof IGoByJake.orefishfarm.menu.AquariumMenu.FishSlot && x.hasItem() && m.controller.isForeign(x.getItem())) mouseOn(mc, x);
            }
            case 849 -> shot(mc, "21_wrong_tank_tooltip_screen");
            case 850 -> run.accept((l, p) -> {
                PipeNet n = PipeNetworks.get(l).netAt(new BlockPos(3, Y, 5));
                if (n != null) PipeMenu.open(p, n, new BlockPos(3, Y, 5));
            });
            case 899 -> mouseOn(mc, mc.player.containerMenu.slots.get(0));
            case 870 -> LINES.add((mc.player.containerMenu instanceof PipeMenu m && m.endpoints.size() == 2 && m.commands.size() == 1 ? "PASS" : "FAIL") + " the pipe screen's lists are there soon after it opens");
            case 909 -> shot(mc, "22_pipe_fish_tooltip_screen");
            case 940 -> mc.player.closeContainer();
            // a stepped tank (a tower of 3 beside one of 2), and a row across a chunk section's edge, filled again and again by hand
            case 941 -> run.accept((l, p) -> {
                for (int y = 0; y < 3; y++) l.setBlockAndUpdate(new BlockPos(4, FAR + y, 10), Registry.FISH_TANK.get().defaultBlockState());
                for (int y = 0; y < 2; y++) l.setBlockAndUpdate(new BlockPos(4, FAR + y, 11), Registry.FISH_TANK.get().defaultBlockState());
                for (int x = 14; x <= 16; x++) l.setBlockAndUpdate(new BlockPos(x, FAR, 10), Registry.FISH_TANK.get().defaultBlockState());
                p.teleportTo(l, 3.2, FAR + 0.4, 13.2, java.util.Set.of(), -165F, 10F, true);
            });
            case 965 -> shot(mc, "23_stepped_tank_0");
            case 966 -> run.accept((l, p) -> p.teleportTo(l, 3.4, FAR + 1.2, 7.8, java.util.Set.of(), -14F, 24F, true));
            case 980 -> shot(mc, "23_stepped_tank_1");
            case 981 -> run.accept((l, p) -> p.teleportTo(l, 5.9, FAR + 0.6, 13.4, java.util.Set.of(), 158F, 14F, true));
            case 995 -> shot(mc, "23_stepped_tank_2");
            case 996 -> run.accept((l, p) -> p.teleportTo(l, 15.5, FAR + 0.1, 7.2, java.util.Set.of(), 0F, 22F, true));
            default -> {
                int k = (t - 1020) / 30, at = (t - 1020) % 30;
                if (t < 1020) return;
                if (k >= 8) {
                    end = 0;
                    return;
                }
                BlockPos hit = new BlockPos(14 + k * 2 % 3, FAR, 10);
                if (at == 0) run.accept((l, p) -> p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(k % 2 == 0 ? Registry.VOID_BUCKET.get() : Items.WATER_BUCKET)));
                if (at == 6) mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(hit), net.minecraft.core.Direction.NORTH, hit, false));
                if (at == 26) {
                    StringBuilder s = new StringBuilder();
                    for (int x = 14; x <= 16; x++) s.append(mc.level.getBlockState(new BlockPos(x, FAR, 10)).getValue(IGoByJake.orefishfarm.block.TankBlock.LOOK)).append(' ');
                    LINES.add("note: after fill " + k + " at x " + hit.getX() + " the client has " + s);
                    shot(mc, "24_refill_" + k);
                }
            }
        }
    }

    private static void click(Minecraft mc, double x, double y) {
        var at = new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
        mc.gui.screen().mouseClicked(at, false);
        mc.gui.screen().mouseReleased(at);
    }

    /** Fish models the game refused (a fin at an angle it doesn't take, say) show as a pink cube and no error. */
    private static void models() {
        List<String> none = new ArrayList<>();
        int n = 0;
        for (var f : IGoByJake.orefishfarm.data.FishData.allFish()) {
            if (!OreFishFarm.MODID.equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(f.item()).getNamespace())) continue;
            n++;
            if (!IGoByJake.orefishfarm.client.FishRender.hasModel(new ItemStack(f.item()))) none.add(f.item().toString());
        }
        LINES.add((none.isEmpty() && n >= 15 ? "PASS " : "FAIL ") + n + " fish have their models, without: " + none);
    }

    private static void mouseOn(Minecraft mc, net.minecraft.world.inventory.Slot slot) {
        var cp = IGoByJake.orefishfarm.platform.ClientPlatform.get();
        if (!(mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> s)) {
            LINES.add("FAIL no screen for the mouse");
            return;
        }
        double k = mc.getWindow().getScreenWidth() / (double) mc.getWindow().getGuiScaledWidth();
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

    private static final int HIGH = Y + 20, FAR = Y + 30;
    private static boolean bubble;
    private static double rodX, rodY;

    /** Tropical fish are drawn in their own pattern and colours, and one without any gets some. */
    private static void varieties() {
        int right = 0;
        for (int i = 0; i < 6; i++) {
            var v = net.minecraft.world.entity.animal.fish.TropicalFish.COMMON_VARIANTS.get(i * 3);
            ItemStack b = new ItemStack(Items.TROPICAL_FISH_BUCKET);
            IGoByJake.orefishfarm.data.Variety.set(b, v);
            FishGenes.ensure(b, net.minecraft.util.RandomSource.create());
            if (IGoByJake.orefishfarm.client.FishLook.mob(IGoByJake.orefishfarm.data.FishData.loose(b)) instanceof net.minecraft.world.entity.animal.fish.TropicalFish f && f.getBaseColor() == v.baseColor() && f.getPatternColor() == v.patternColor() && f.getPattern() == v.pattern()) right++;
        }
        ItemStack plain = new ItemStack(Items.TROPICAL_FISH_BUCKET);
        FishGenes.ensure(plain, net.minecraft.util.RandomSource.create());
        LINES.add((right == 6 && IGoByJake.orefishfarm.data.Variety.has(plain) ? "PASS " : "FAIL ") + right + " of 6 tropical fish are drawn as themselves");
    }

    private static void newFish(ServerLevel l) {
        for (int x = -4; x <= 14; x++) for (int z = 2; z <= 16; z++) l.setBlockAndUpdate(new BlockPos(x, HIGH - 1, z), Blocks.SMOOTH_STONE.defaultBlockState());
        Block tank = Registry.FISH_TANK.get();
        for (int x = 1; x <= 2; x++) for (int y = 0; y < 2; y++) l.setBlockAndUpdate(new BlockPos(x, HIGH + y, 10), tank.defaultBlockState());
        for (int x : new int[]{5, 8, 9}) l.setBlockAndUpdate(new BlockPos(x, HIGH, 10), tank.defaultBlockState());
        BlockPos snails = new BlockPos(1, HIGH, 10), lava = new BlockPos(5, HIGH, 10), water = new BlockPos(8, HIGH, 10);
        for (int i = 0; i < 2; i++) LINES.add((tank(l, snails).insertFishAnywhere(bucket(l, Registry.SLIME_SNAIL.get())) ? "PASS" : "FAIL") + " slime snail into the tank");
        Aquarium.convert(l, tank(l, lava), OreFishFarm.id("heated"), null);
        LINES.add((tank(l, lava).insertFishAnywhere(bucket(l, Registry.DEBRIS_SNAIL.get())) ? "PASS" : "FAIL") + " debris snail into the lava tank");
        tank(l, lava).insertFishAnywhere(bucket(l, Registry.ANGLOWFISH.get()));
        for (int i = 0; i < 4; i++) { // three known kinds, and a bucket that says nothing
            ItemStack b = new ItemStack(Items.TROPICAL_FISH_BUCKET);
            if (i < 3) IGoByJake.orefishfarm.data.Variety.set(b, net.minecraft.world.entity.animal.fish.TropicalFish.COMMON_VARIANTS.get(new int[]{5, 7, 0}[i]));
            LINES.add((((TankBlockEntity) l.getBlockEntity(new BlockPos(8 + i / 2, HIGH, 10))).insertFishAnywhere(b) ? "PASS" : "FAIL") + " tropical fish into the tank");
        }
        int n = 0;
        for (Item f : new Item[]{Registry.DEBRIS_SNAIL.get(), Registry.SLIME_SNAIL.get(), Registry.ANGLOWFISH.get(), Registry.LAZULIONFISH.get(), Registry.STONEFISH.get(), Registry.RED_LAMPFISH.get(), Registry.DORADO.get()}) {
            Entity e = FishBucketItem.release(l, bucket(l, f), new BlockPos(8 - n, HIGH, 7));
            if (e instanceof Mob m) {
                if (n > 1) m.setNoGravity(true);
                m.setNoAi(true);
                m.setYRot(60F);
                m.yBodyRot = m.yHeadRot = 60F;
                m.addTag("shown");
            } else LINES.add("FAIL no mob for " + f);
            n++;
        }
    }

    /** Gives the Shell Sinker five fish, so its popup has two pages (without other mods it only has three). */
    private static void manyFish() {
        try {
            var f = Tackle.class.getDeclaredField("bonuses");
            f.setAccessible(true);
            var map = new java.util.HashMap<>(Tackle.all());
            List<Tackle.Bonus> list = new java.util.ArrayList<>(map.getOrDefault(Registry.SHELL_SINKER.get(), List.of()));
            for (Item i : new Item[]{Registry.MUDSKIPPER.get(), Registry.GLASS_EEL.get()}) list.add(new Tackle.Bonus(i, 0.05F, "water", null));
            map.put(Registry.SHELL_SINKER.get(), list);
            f.set(null, map);
        } catch (ReflectiveOperationException e) {
            LINES.add("FAIL " + e);
        }
    }

    private static boolean at(PipeMenu m, int endpoint, BlockPos pos) {
        var e = m.endpoint(endpoint);
        return e != null && e.pos().equals(pos);
    }

    private static void edit(Minecraft mc, int op, int a, int b, ItemStack item) {
        if (mc.player.containerMenu instanceof PipeMenu m) PipePackets.edit(m.containerId, op, a, b, "", item);
        else LINES.add("FAIL pipe screen isn't open for edit " + op);
    }

    private static void build(ServerLevel l, ServerPlayer p) {
        for (int x = -4; x <= 18; x++) for (int z = -4; z <= 14; z++) {
            l.setBlockAndUpdate(new BlockPos(x, Y - 1, z), Blocks.SMOOTH_STONE.defaultBlockState());
            for (int y = 0; y < 6; y++) l.setBlockAndUpdate(new BlockPos(x, Y + y, z), Blocks.AIR.defaultBlockState());
        }
        Block tank = Registry.FISH_TANK.get(), pipe = Registry.PIPE_TANK.get();
        for (int x = 3; x <= 5; x++) l.setBlockAndUpdate(new BlockPos(x, Y, 9), tank.defaultBlockState());
        for (int x = 3; x <= 4; x++) l.setBlockAndUpdate(new BlockPos(x, Y + 1, 9), tank.defaultBlockState());
        for (int x : new int[]{9, 11, 13}) l.setBlockAndUpdate(new BlockPos(x, Y, 9), tank.defaultBlockState());
        l.setBlockAndUpdate(CHEST_A, Blocks.CHEST.defaultBlockState());
        l.setBlockAndUpdate(CHEST_B, Blocks.CHEST.defaultBlockState());
        for (int x = 2; x <= 7; x++) l.setBlockAndUpdate(new BlockPos(x, Y, 5), pipe.defaultBlockState());
        for (int y = 1; y <= 2; y++) l.setBlockAndUpdate(new BlockPos(6, Y + y, 5), pipe.defaultBlockState());
    }

    private static ItemStack bucket(ServerLevel l, Item species) {
        ItemStack s = FishBucketItem.of(species);
        FishGenes.ensure(s, l.getRandom());
        return s;
    }

    private static TankBlockEntity tank(ServerLevel l, BlockPos p) {
        return ((TankBlockEntity) l.getBlockEntity(p)).controllerOrSelf();
    }

    private static void fill(ServerLevel l, ServerPlayer p) {
        TankBlockEntity big = tank(l, TANK);
        for (Item i : new Item[]{Registry.IRONPAIMA.get(), Registry.DORADO.get(), Registry.CUPRUM_EEL.get(), Registry.FUR_BEARING_TROUT.get()})
            LINES.add((big.insertFishAnywhere(bucket(l, i)) ? "PASS " : "FAIL ") + i + " into the tank");
        big.insertFishAnywhere(new ItemStack(Items.TROPICAL_FISH_BUCKET));
        // newborns: plain fish items, drawn as the live fish at half size
        for (Item i : new Item[]{Registry.DORADO.get(), Items.COD}) {
            ItemStack baby = new ItemStack(i);
            FishGenes.ensure(baby, l.getRandom());
            IGoByJake.orefishfarm.data.StackData.edit(baby, t -> t.getCompoundOrEmpty(FishGenes.KEY).putBoolean("Newborn", true));
            LINES.add((FishGenes.isNewborn(baby) && big.insertFishAnywhere(baby) ? "PASS " : "FAIL ") + i + " newborn into the tank");
        }
        big.insertShared(new ItemStack(Registry.FISH_FOOD.get(), 16));
        BlockPos lava = new BlockPos(9, Y, 9), empty = new BlockPos(11, Y, 9), power = new BlockPos(13, Y, 9);
        Aquarium.convert(l, tank(l, lava), OreFishFarm.id("heated"), null);
        ItemStack marlin = bucket(l, Registry.OBSIDMARLIN.get());
        FishBucketItem.setHabitat(marlin, OreFishFarm.id("heated"));
        tank(l, lava).insertFishAnywhere(marlin.copy());
        Aquarium.convert(l, tank(l, empty), OreFishFarm.id("void"), null);
        tank(l, empty).insertFishAnywhere(bucket(l, Registry.PEARL_EYE.get()));
        Aquarium.convert(l, tank(l, power), null, TankRole.POWER);
        Aquarium.placeCoil(l, power);
        tank(l, power).insertFishAnywhere(bucket(l, Registry.CUPRUM_EEL.get()));

        if (l.getBlockEntity(CHEST_A) instanceof ChestBlockEntity c) c.setItem(0, new ItemStack(Items.IRON_INGOT, 64));
        PipeNetworks nets = PipeNetworks.get(l);
        nets.flush();
        PipeNet n = nets.netAt(new BlockPos(3, Y, 5));
        ItemStack cod = new ItemStack(Items.COD_BUCKET);
        FishGenes.ensure(cod, l.getRandom());
        LINES.add((n != null && n.addFish(l, cod) ? "PASS" : "FAIL") + " cod into the pipes");

        // fish mobs, held still
        int i = 0;
        for (Item f : new Item[]{Registry.IRONPAIMA.get(), Registry.DORADO.get(), Registry.OBSIDMARLIN.get(), Registry.STONEFISH.get()}) {
            Entity e = FishBucketItem.release(l, bucket(l, f), new BlockPos(9 + i * 2, Y + 1, 6));
            if (e instanceof Mob m) {
                m.setNoAi(true);
                m.setNoGravity(true);
                m.addTag("shown");
            } else LINES.add("FAIL no mob for " + f);
            i++;
        }

        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        Tackle.set(rod, new ItemStack(Registry.PUFFLOATER.get()));
        ItemStack[] bar = {new ItemStack(Registry.FISH_TANK.get()), new ItemStack(Registry.PIPE_TANK.get()), bucket(l, Registry.CUPRUM_EEL.get()), marlin,
                cod.copy(), new ItemStack(Registry.VOID_BUCKET.get()), new ItemStack(Registry.OBSIDIAN_SINKER.get()), bucket(l, Registry.GLASS_EEL.get()), rod};
        for (int s = 0; s < bar.length; s++) p.getInventory().setItem(s, bar[s]);
        p.getInventory().setItem(9, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(OreFishFarm.id("dorado_spawn_egg"))));
        p.getInventory().setItem(10, new ItemStack(Registry.IRONPAIMA.get()));
        p.getInventory().setItem(11, new ItemStack(Registry.CHARGE_HARVESTER.get()));
        p.inventoryMenu.broadcastChanges();
    }

    /** After a screen is drawn (each loader calls this): the tooltip of one item, as if the mouse was on it, and the tackle popup. */
    public static void drawn(net.minecraft.client.gui.screens.Screen screen, net.minecraft.client.gui.GuiGraphicsExtractor g) {
        if (ON && bubble && screen instanceof InventoryScreen s) { // as if the mouse was carrying a piece over the rod
            var slot = s.getMenu().slots.get(44);
            var cp = IGoByJake.orefishfarm.platform.ClientPlatform.get();
            rodX = cp.guiLeft(s) + slot.x + 8;
            rodY = cp.guiTop(s) + slot.y + 8;
            s.getMenu().setCarried(new ItemStack(Registry.PUFFLOATER.get()));
            IGoByJake.orefishfarm.client.TackleBubble.render(s, g, rodX, rodY);
        }
        if (ON && !tooltip.isEmpty()) {
            g.setTooltipForNextFrame(Minecraft.getInstance().font, tooltip, 20, 40);
            g.extractDeferredElements(0, 0, 0F);
        }
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
        if (name.contains("screen")) LINES.add((mc.gui.screen() != null ? "PASS " : "FAIL ") + name + " is open");
        LINES.add("shot " + name + " screen " + (mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName()));
    }

    private static void finish(Minecraft mc) {
        if (mc.player != null) { // resting on a rod: nothing for a third of a second, then its bubble; another rod starts over
            var a = mc.player.inventoryMenu.getSlot(42);
            var b = mc.player.inventoryMenu.getSlot(41);
            boolean ok = IGoByJake.orefishfarm.client.TackleBubble.lingered(a, false, 1000) == null && IGoByJake.orefishfarm.client.TackleBubble.lingered(a, false, 1300) == null && IGoByJake.orefishfarm.client.TackleBubble.lingered(a, false, 1340) == a
                    && IGoByJake.orefishfarm.client.TackleBubble.lingered(b, false, 1350) == null && IGoByJake.orefishfarm.client.TackleBubble.lingered(b, true, 1351) == b;
            LINES.add((ok ? "PASS " : "FAIL ") + "the tackle popup waits a third of a second");
        }
        LINES.add(LINES.stream().anyMatch(s -> s.startsWith("FAIL")) ? "RESULT FAIL" : "RESULT PASS");
        try {
            Files.write(Path.of("demo.txt"), LINES);
        } catch (java.io.IOException e) {
            e.printStackTrace();
        }
        ticks = 1_000_000;
        mc.stop();
    }
}
