package IGoByJake.orefishfarm.selftest.client;

import IGoByJake.orefishfarm.FishBucketItem;
import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.block.Aquarium;
import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.block.TankRole;
import IGoByJake.orefishfarm.data.FishData;
import IGoByJake.orefishfarm.data.FishGenes;
import IGoByJake.orefishfarm.menu.AquariumMenu;
import IGoByJake.orefishfarm.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** Build-only: opens the tank screen on every kind of tank and saves pictures. Run with -Dorefishfarm.demo=screens. */
public final class ScreenDemo {
    private static final boolean ON = "screens".equals(System.getProperty("orefishfarm.demo"));
    private static final int Y = 71;
    private static final List<String> LINES = new ArrayList<>();
    private static final List<Runnable> STEPS = new ArrayList<>();
    private static int at;
    private static long last;
    private static boolean done;

    private ScreenDemo() {}

    /** Every client tick (each loader calls this). */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (!ON || done || mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (STEPS.isEmpty()) script(mc);
        if (System.currentTimeMillis() - last < 2000) return;
        try {
            if (at < STEPS.size()) STEPS.get(at++).run();
            else {
                done = true;
                LINES.add("RESULT " + (LINES.stream().anyMatch(s -> s.startsWith("FAIL")) ? "FAIL" : "PASS"));
                Files.write(Path.of("demo.txt"), LINES);
                mc.stop();
            }
        } catch (Throwable e) {
            LINES.add("FAIL step " + at + ": " + e);
            e.printStackTrace();
        }
        last = System.currentTimeMillis();
    }

    private static void server(BiConsumer<ServerLevel, ServerPlayer> r) {
        STEPS.add(() -> {
            var s = Minecraft.getInstance().getSingleplayerServer();
            s.execute(() -> {
                try {
                    r.accept(s.overworld(), s.getPlayerList().getPlayers().get(0));
                } catch (Throwable e) {
                    LINES.add("FAIL server: " + e);
                    e.printStackTrace();
                }
            });
        });
    }

    private static void shot(String name) {
        STEPS.add(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (!(mc.screen instanceof AbstractContainerScreen<?>)) LINES.add("FAIL no screen for " + name);
            Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> {});
        });
    }

    private static void open(int x) {
        server((l, p) -> {
            p.teleportTo(l, x + 0.5, Y + 1, -1.5, 0F, 20F);
            TankBlockEntity t = tank(l, x);
            Platform.get().openMenu(p, t, t::writeMenu);
        });
    }

    private static TankBlockEntity tank(ServerLevel l, int x) {
        return ((TankBlockEntity) l.getBlockEntity(new BlockPos(x, Y, 0))).controllerOrSelf();
    }

    private static void fill(ServerLevel l, int x, int w, int h, int d) {
        for (int i = 0; i < w; i++) for (int j = 0; j < h; j++) for (int k = 0; k < d; k++) l.setBlockAndUpdate(new BlockPos(x + i, Y + j, k), Registry.FISH_TANK.get().defaultBlockState());
    }

    private static ItemStack bucket(ServerLevel l, Item f) {
        ItemStack s = f == Items.COD ? new ItemStack(Items.COD_BUCKET) : f == Items.SALMON ? new ItemStack(Items.SALMON_BUCKET) : FishBucketItem.of(f);
        FishGenes.ensure(s, l.random);
        return s;
    }

    private static void add(ServerLevel l, int x, ItemStack food, Item... fish) {
        TankBlockEntity t = tank(l, x);
        for (Item f : fish) if (!t.insertFishAnywhere(bucket(l, f))) LINES.add("FAIL no room for " + f);
        if (!food.isEmpty()) t.insertShared(food);
    }

    /** A fish model Minecraft refuses (a fin at an angle it doesn't take, say) is dropped with no crash; find those here. */
    private static void models(Minecraft mc) {
        int n = 0;
        var missing = mc.getModelManager().getMissingModel();
        for (var file : mc.getResourceManager().listResources("models/fish", r -> r.getNamespace().equals(OreFishFarm.MODID) && r.getPath().endsWith(".json")).keySet()) {
            String path = file.getPath().substring("models/".length(), file.getPath().length() - ".json".length());
            var m = IGoByJake.orefishfarm.platform.ClientPlatform.get().model(OreFishFarm.id(path));
            n++;
            if (path.startsWith("fish/") && (m == null || m == missing)) LINES.add("FAIL missing model " + path);
        }
        LINES.add((n > 30 ? "ok " : "FAIL only ") + n + " fish models looked at");
    }

    /** Tropical fish are drawn in their own pattern and colours, and one without any gets some. */
    private static void varieties() {
        int right = 0;
        for (int i = 0; i < 6; i++) {
            var v = net.minecraft.world.entity.animal.TropicalFish.COMMON_VARIANTS.get(i * 3);
            ItemStack b = new ItemStack(Items.TROPICAL_FISH_BUCKET);
            IGoByJake.orefishfarm.data.Variety.set(b, v);
            FishGenes.ensure(b, net.minecraft.util.RandomSource.create());
            if (IGoByJake.orefishfarm.client.FishLook.mob(IGoByJake.orefishfarm.data.FishData.loose(b)) instanceof net.minecraft.world.entity.animal.TropicalFish f && f.getBaseColor() == v.baseColor() && f.getPatternColor() == v.patternColor() && f.getVariant() == v.pattern()) right++;
        }
        ItemStack plain = new ItemStack(Items.TROPICAL_FISH_BUCKET);
        FishGenes.ensure(plain, net.minecraft.util.RandomSource.create());
        LINES.add((right == 6 && IGoByJake.orefishfarm.data.Variety.has(plain) ? "PASS " : "FAIL ") + right + " of 6 tropical fish are drawn as themselves");
    }

    private static final int[] ROD_AT = {8, 20, 40}; // hotbar, rows, off hand

    /** Clips a piece onto a rod in each part of the creative screen's Inventory tab, as a click on the popup's slot does. */
    private static void clipInCreative(Minecraft mc) {
        try {
            for (int at : ROD_AT) {
                var s = new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), false);
                mc.setScreen(s);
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

    private static void script(Minecraft mc) {
        STEPS.add(() -> models(mc));
        STEPS.add(() -> varieties());
        server((l, p) -> {
            p.setGameMode(GameType.CREATIVE);
            for (int at : ROD_AT) p.getInventory().setItem(at, new ItemStack(Items.FISHING_ROD));
        });
        STEPS.add(() -> {});
        STEPS.add(() -> clipInCreative(mc));
        STEPS.add(() -> {});
        server((l, p) -> {
            clippedOnServer(p);
            p.getInventory().clearContent();
        });
        server((l, p) -> {
            p.setGameMode(GameType.CREATIVE);
            l.setDayTime(6000);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.teleportTo(l, 0.5, Y + 1, -1.5, 0F, 20F);
            for (int x = -2; x < 44; x++) for (int z = -3; z < 0; z++) l.setBlockAndUpdate(new BlockPos(x, Y - 1, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            fill(l, 0, 6, 2, 3);
            fill(l, 10, 2, 1, 1);
            fill(l, 16, 1, 1, 1);
            fill(l, 22, 3, 1, 1);
            fill(l, 30, 3, 2, 3);
            fill(l, 38, 3, 2, 2);
        });
        server((l, p) -> {
            Aquarium.convert(l, tank(l, 10), OreFishFarm.id("heated"), null);
            Aquarium.convert(l, tank(l, 16), OreFishFarm.id("void"), null);
            Aquarium.convert(l, tank(l, 22), null, TankRole.POWER);
            Aquarium.convert(l, tank(l, 38), OreFishFarm.id("void"), null);
        });
        server((l, p) -> {
            ItemStack food = new ItemStack(Registry.FISH_FOOD.get(), 40);
            add(l, 0, food.copy(), Registry.DORADO.get(), Registry.IRONPAIMA.get(), Registry.CUPRUM_EEL.get(), Registry.LAZULIONFISH.get(), Registry.RED_LAMPFISH.get(), Registry.OBSIDMARLIN.get(), Registry.STONEFISH.get(),
                    Registry.GLASS_EEL.get(), Registry.SANDSHARK.get(), Registry.MUDSKIPPER.get(), Registry.BARKACUDA.get(), Registry.FUR_BEARING_TROUT.get(), Registry.SLIME_SNAIL.get(), Items.COD, Items.SALMON, Registry.DORADO.get(), Registry.IRONPAIMA.get());
            ItemStack baby = new ItemStack(Registry.DORADO.get());
            FishGenes.ensure(baby, l.random);
            baby.getOrCreateTag().getCompound(FishGenes.KEY).putBoolean("Newborn", true);
            baby.getOrCreateTag().getCompound(FishGenes.KEY).putBoolean("Unseen", true);
            if (!tank(l, 0).insertFishAnywhere(baby)) LINES.add("FAIL no room for the baby");
            tank(l, 0).insertShared(new ItemStack(Registry.GOLD_SCALE.get(), 5));
            add(l, 10, food.copy(), Registry.OBSIDMARLIN.get(), Registry.ANGLOWFISH.get(), Registry.DEBRIS_SNAIL.get());
            add(l, 16, ItemStack.EMPTY, Registry.PEARL_EYE.get());
            add(l, 22, food.copy(), Registry.CUPRUM_EEL.get(), Registry.CUPRUM_EEL.get());
            add(l, 30, food.copy(), Registry.DORADO.get(), Registry.IRONPAIMA.get());
        });
        for (int i = 0; i < 6; i++) STEPS.add(() -> {}); // some food eaten, some power made
        open(0);
        shot("1_water_big");
        STEPS.add(() -> mouseOn(1));
        shot("2_water_stats");
        server((l, p) -> {
            p.containerMenu.setCarried(new ItemStack(Items.WATER_BUCKET));
            p.containerMenu.broadcastChanges();
        });
        STEPS.add(() -> {});
        STEPS.add(() -> {
            // the fish itself, not its bucket; a water bucket takes it out alive and brings it back in
            if (mc.player.containerMenu instanceof AquariumMenu m) {
                ItemStack s = m.getSlot(0).getItem();
                LINES.add((FishData.isLive(s) ? "ok" : "FAIL") + " slot 0 holds " + s);
                boolean habitat = net.minecraft.client.gui.screens.Screen.getTooltipFromItem(mc, s).stream().anyMatch(t -> t.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents c
                        && c.getKey().equals(IGoByJake.orefishfarm.TooltipEvents.HABITAT_KEY));
                LINES.add((habitat ? "ok" : "FAIL") + " its tooltip names its habitat");
                mc.gameMode.handleInventoryMouseClick(m.containerId, 0, 0, net.minecraft.world.inventory.ClickType.PICKUP, mc.player);
            }
        });
        STEPS.add(() -> {
            ItemStack s = mc.player.containerMenu.getCarried();
            LINES.add((FishData.isFish(s) ? "ok" : "FAIL") + " picked up " + s);
        });
        shot("3_water_carrying");
        STEPS.add(() -> mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId, 30, 0, net.minecraft.world.inventory.ClickType.PICKUP, mc.player));
        STEPS.add(() -> {
            ItemStack s = mc.player.containerMenu.getCarried();
            LINES.add((s.is(Items.WATER_BUCKET) ? "ok" : "FAIL") + " in the hand after putting it back: " + s);
        });
        shot("4_water_put_back");
        STEPS.add(() -> mouseOn(-1));
        String[] names = {"5_lava_small", "6_void_single", "7_power", "8_water_mid"};
        int[] xs = {10, 16, 22, 30};
        for (int i = 0; i < 4; i++) {
            STEPS.add(() -> mc.player.closeContainer());
            open(xs[i]);
            shot(names[i]);
        }
        STEPS.add(() -> { // a fish picked up by hand: it dies, and its soul floats off
            var s = (AbstractContainerScreen<?>) mc.screen;
            double x = (s.width - 194) / 2 + AquariumMenu.FISH_X + 8, y = (s.height - ((AquariumMenu) s.getMenu()).invY - 100) / 2 + AquariumMenu.FISH_Y + 8;
            s.mouseClicked(x, y, 0);
            s.mouseReleased(x, y, 0);
            LINES.add((s.getMenu().getCarried().is(Registry.DORADO.get()) && !s.getMenu().getSlot(0).hasItem() ? "ok" : "FAIL") + " dead fish in the hand: " + s.getMenu().getCarried());
            for (int i = 0; i < 3; i++) { // part of the way up (a step is longer than a soul lasts)
                final int n = i;
                java.util.concurrent.CompletableFuture.delayedExecutor(300 + 450 * i, java.util.concurrent.TimeUnit.MILLISECONDS)
                        .execute(() -> mc.execute(() -> Screenshot.grab(mc.gameDirectory, "9_soul_" + n + ".png", mc.getMainRenderTarget(), c -> {})));
            }
        });
        STEPS.add(() -> mc.player.closeContainer());
        server((l, p) -> { // room to stand lower than the tank
            for (int x = 13; x < 20; x++) for (int z = -3; z < 0; z++) l.removeBlock(new BlockPos(x, Y - 1, z), false);
        });
        for (int i = 0; i < 6; i++) { // the void tank's fish from close by
            final int n = i;
            server((l, p) -> p.teleportTo(l, 16.5 + (n - 2.5) * 0.35, Y - 1.0 + n * 0.12, -0.75, (float) (n - 2.5) * 16F, 2F + n * 7F));
            STEPS.add(() -> {});
            STEPS.add(() -> Screenshot.grab(mc.gameDirectory, "12_void_fish_" + n + ".png", mc.getMainRenderTarget(), c -> {}));
        }
        for (int i = 0; i < 8; i++) { // from above: the eyes show through the Pearl-eye's dome, the spine through the Glass Eel
            final int n = i;
            server((l, p) -> p.teleportTo(l, 16.5 + (n % 4 - 1.5) * 0.4, Y - 0.35 + n / 4 * 0.45, n < 4 ? -0.6 : -0.3, (n % 4 - 1.5F) * 22F, n < 4 ? 38F : 62F));
            STEPS.add(() -> {});
            STEPS.add(() -> Screenshot.grab(mc.gameDirectory, "15_dome_" + n + ".png", mc.getMainRenderTarget(), c -> {}));
        }
        for (int i = 0; i < 2; i++) { // a bigger void tank's decor
            final int n = i;
            server((l, p) -> p.teleportTo(l, 38.6 + n * 1.8, Y + 0.6, -2.2, -18F + n * 36F, 32F));
            STEPS.add(() -> {});
            STEPS.add(() -> Screenshot.grab(mc.gameDirectory, "14_void_decor_" + n + ".png", mc.getMainRenderTarget(), c -> {}));
        }
        // the Pearl-eye at midnight: its eyes and lights stay bright
        for (int i = 0; i < 2; i++) {
            final int n = i;
            server((l, p) -> {
                l.setDayTime(18000);
                p.teleportTo(l, 16.5 + (n - 0.5) * 0.9, Y - 0.9, -0.75, (float) (n - 0.5) * 36F, 8F);
            });
            STEPS.add(() -> {});
            STEPS.add(() -> Screenshot.grab(mc.gameDirectory, "13_void_fish_night_" + n + ".png", mc.getMainRenderTarget(), c -> {}));
        }
        server((l, p) -> l.setDayTime(6000));
        pipes(mc);
        // tanks broken with fish in them
        server((l, p) -> {
            p.teleportTo(l, 31.5, Y + 2, -3.5, 0F, 35F);
            for (int x = 28; x < 36; x++) for (int z = 0; z < 5; z++) l.setBlockAndUpdate(new BlockPos(x, Y - 1, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            add(l, 30, ItemStack.EMPTY, Registry.LAZULIONFISH.get(), Registry.SANDSHARK.get(), Registry.STONEFISH.get(), Registry.FUR_BEARING_TROUT.get());
        });
        STEPS.add(() -> {});
        server((l, p) -> {
            for (int i = 0; i < 3; i++) for (int j = 0; j < 2; j++) for (int k = 0; k < 3; k++) l.removeBlock(new BlockPos(30 + i, Y + j, k), false);
        });
        for (int i = 0; i < 3; i++) STEPS.add(() -> {});
        STEPS.add(() -> Screenshot.grab(mc.gameDirectory, "11_flopped_out.png", mc.getMainRenderTarget(), c -> {}));
        STEPS.add(() -> {});
    }

    /** A pipe network with named inventories, commands and fish. */
    private static void pipes(Minecraft mc) {
        BlockPos at = new BlockPos(40, Y, 0);
        server((l, p) -> {
            p.teleportTo(l, 40.5, Y + 1, -1.5, 0F, 20F);
            for (int i = 0; i < 9; i++) l.setBlockAndUpdate(at.east(i), Registry.PIPE_TANK.get().defaultBlockState());
            var b = new net.minecraft.world.level.block.Block[]{net.minecraft.world.level.block.Blocks.FURNACE, net.minecraft.world.level.block.Blocks.CHEST, net.minecraft.world.level.block.Blocks.BARREL,
                    Registry.FISH_TANK.get(), net.minecraft.world.level.block.Blocks.HOPPER, net.minecraft.world.level.block.Blocks.SMOKER};
            for (int i = 0; i < b.length; i++) l.setBlockAndUpdate(at.east(i + i / 2).south(), b[i].defaultBlockState());
        });
        STEPS.add(() -> {});
        server((l, p) -> {
            var net = IGoByJake.orefishfarm.pipe.PipeNetworks.get(l).netAt(at);
            for (Item f : new Item[]{Registry.CUPRUM_EEL.get(), Items.COD, Registry.MUDSKIPPER.get()}) LINES.add((net.addFish(l, bucket(l, f)) ? "ok" : "note: no slot") + " hauling " + f);
            IGoByJake.orefishfarm.pipe.PipeMenu.open(p, net, at);
        });
        STEPS.add(() -> {});
        Item[] what = {Registry.GOLD_SCALE.get(), Items.IRON_INGOT, Items.COD};
        for (int i = 0; i < 3; i++) {
            final int n = i;
            STEPS.add(() -> edit(mc, IGoByJake.orefishfarm.pipe.PipePackets.ADD, 0, 0, ItemStack.EMPTY));
            STEPS.add(() -> {
                edit(mc, IGoByJake.orefishfarm.pipe.PipePackets.FILTER, n, 0, new ItemStack(what[n]));
                edit(mc, IGoByJake.orefishfarm.pipe.PipePackets.FROM, n, n + 1, ItemStack.EMPTY);
                edit(mc, IGoByJake.orefishfarm.pipe.PipePackets.TO, n, n + 2, ItemStack.EMPTY);
                if (n == 1) edit(mc, IGoByJake.orefishfarm.pipe.PipePackets.KEEP, n, 32, ItemStack.EMPTY);
                if (n < 2) edit(mc, IGoByJake.orefishfarm.pipe.PipePackets.TOGGLE, n, 0, ItemStack.EMPTY);
            });
        }
        STEPS.add(() -> {});
        shot("9_pipes");
        STEPS.add(() -> LINES.add((FishData.isLive(mc.player.containerMenu.getSlot(0).getItem()) ? "ok" : "FAIL") + " pipe slot 0 holds " + mc.player.containerMenu.getSlot(0).getItem()));
        STEPS.add(() -> mc.player.closeContainer());
    }

    private static void edit(Minecraft mc, int op, int a, int b, ItemStack item) {
        IGoByJake.orefishfarm.pipe.PipePackets.edit(mc.player.containerMenu.containerId, op, a, b, "", item);
    }

    /** Puts the mouse on a slot of the open screen, or away from it (-1). */
    private static void mouseOn(int index) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof AbstractContainerScreen<?> s)) return;
        var slot = s.getMenu().slots.get(Math.max(0, index));
        double k = mc.getWindow().getGuiScale();
        int w = 194, h = ((AquariumMenu) s.getMenu()).invY + 100;
        double x = index < 0 ? 2 : (mc.getWindow().getGuiScaledWidth() - w) / 2 + slot.x + 8, y = index < 0 ? 2 : (mc.getWindow().getGuiScaledHeight() - h) / 2 + slot.y + 8;
        try {
            // the mouse's place: the only two doubles that hold it, whatever they are called here
            int n = 0;
            for (var f : MouseHandler.class.getDeclaredFields()) {
                if (f.getType() != double.class || n > 1) continue;
                f.setAccessible(true);
                f.setDouble(mc.mouseHandler, (n++ == 0 ? x : y) * k);
            }
        } catch (ReflectiveOperationException e) {
            LINES.add("FAIL " + e);
        }
    }
}
