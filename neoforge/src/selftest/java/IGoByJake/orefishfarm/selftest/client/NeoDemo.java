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
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Build-only: opens the self-test's world in a real client, builds a scene (tanks, pipes with a hauling cod, fish
 * mobs, items), opens the screens and saves pictures of each. Run with {@code -Dorefishfarm.demo=true}.
 */
@EventBusSubscriber(modid = OreFishFarm.MODID, value = Dist.CLIENT)
public final class NeoDemo {
    private static final boolean ON = System.getProperty("orefishfarm.demo") != null;
    private static final int Y = 41;
    private static final BlockPos TANK = new BlockPos(3, Y, 9), CHEST_A = new BlockPos(1, Y, 5), CHEST_B = new BlockPos(8, Y, 5);
    private static final List<String> LINES = new ArrayList<>();
    private static int ticks;
    private static ItemStack tooltip = ItemStack.EMPTY;

    private NeoDemo() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON || mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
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
                p.teleportTo(l, 6.5, Y + 0.5, -0.5, 0F, 12F);
                l.setDayTime(6000);
                l.setWeatherParameters(100000, 0, false, false);
            });
            case 40 -> run.accept(NeoDemo::build);
            case 60 -> run.accept(NeoDemo::fill);
            case 160 -> shot(mc, "01_scene");
            case 165 -> run.accept((l, p) -> p.teleportTo(l, 4.5, Y + 1, 4.8, 0F, 8F));
            case 200 -> shot(mc, "02_tank_close");
            case 205 -> run.accept((l, p) -> p.teleportTo(l, 11.5, Y + 0.5, 5.0, 0F, 10F));
            case 240 -> shot(mc, "03_lava_void_power_tanks");
            case 245 -> run.accept((l, p) -> p.teleportTo(l, 4.5, Y + 0.4, 2.2, 0F, 25F));
            case 280 -> shot(mc, "04_pipes");
            case 283 -> run.accept((l, p) -> p.teleportTo(l, 4.5, Y + 0.4, 6.5, 0F, 10F));
            case 285 -> run.accept((l, p) -> {
                if (l.getBlockEntity(TANK) instanceof TankBlockEntity b) {
                    TankBlockEntity c = b.controllerOrSelf();
                    Platform.get().openMenu(p, c, c::writeMenu);
                }
            });
            case 310 -> shot(mc, "05_tank_screen");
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
                run.accept((l, p) -> p.teleportTo(l, 4.5, Y + 0.4, 2.2, 0F, 25F));
            }
            case 430 -> shot(mc, "07_pipes_hauling");
            case 435 -> {
                run.accept((l, p) -> p.setGameMode(GameType.SURVIVAL));
                tooltip = mc.player.getInventory().getItem(2);
            }
            case 445 -> mc.setScreen(new InventoryScreen(mc.player));
            case 470 -> shot(mc, "08_inventory_fish_tooltip");
            case 475 -> tooltip = mc.player.getInventory().getItem(8);
            case 485 -> shot(mc, "09_inventory_rod_tooltip");
            case 700 -> run.accept((l, p) -> {
                int moved = l.getBlockEntity(CHEST_B) instanceof ChestBlockEntity c ? c.countItem(Items.IRON_INGOT) : -1;
                LINES.add((moved > 0 ? "PASS" : "FAIL") + " cod hauled iron to the other chest (" + moved + ")");
            });
            case 720 -> finish(mc);
            default -> {}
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
        FishGenes.ensure(s, l.random);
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
            FishGenes.ensure(baby, l.random);
            IGoByJake.orefishfarm.data.StackData.edit(baby, t -> t.getCompound(FishGenes.KEY).putBoolean("Newborn", true));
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
        FishGenes.ensure(cod, l.random);
        LINES.add((n != null && n.addFish(l, cod) ? "PASS" : "FAIL") + " cod into the pipes");

        // fish mobs, held still
        int i = 0;
        for (Item f : new Item[]{Registry.IRONPAIMA.get(), Registry.DORADO.get(), Registry.OBSIDMARLIN.get(), Registry.STONEFISH.get()}) {
            Entity e = FishBucketItem.release(l, bucket(l, f), new BlockPos(9 + i * 2, Y + 1, 6));
            if (e instanceof Mob m) {
                m.setNoAi(true);
                m.setNoGravity(true);
                m.setInvulnerable(true);
            } else LINES.add("FAIL no mob for " + f);
            i++;
        }

        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        Tackle.set(rod, new ItemStack(Registry.PUFFLOATER.get()));
        ItemStack[] bar = {new ItemStack(Registry.FISH_TANK.get()), new ItemStack(Registry.PIPE_TANK.get()), bucket(l, Registry.CUPRUM_EEL.get()), marlin,
                cod.copy(), new ItemStack(Registry.VOID_BUCKET.get()), new ItemStack(Registry.OBSIDIAN_SINKER.get()), bucket(l, Registry.GLASS_EEL.get()), rod};
        for (int s = 0; s < bar.length; s++) p.getInventory().setItem(s, bar[s]);
        p.getInventory().setItem(9, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(OreFishFarm.id("dorado_spawn_egg"))));
        p.getInventory().setItem(10, new ItemStack(Registry.IRONPAIMA.get()));
        p.getInventory().setItem(11, new ItemStack(Registry.CHARGE_HARVESTER.get()));
        p.inventoryMenu.broadcastChanges();
    }

    /** The tooltip of one item, drawn as if the mouse was on it. */
    @SubscribeEvent
    public static void drawn(ScreenEvent.Render.Post e) {
        if (ON && !tooltip.isEmpty()) e.getGuiGraphics().renderTooltip(Minecraft.getInstance().font, tooltip, 20, 40);
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> {});
        if (name.contains("screen")) LINES.add((mc.screen != null ? "PASS " : "FAIL ") + name + " is open");
        LINES.add("shot " + name + " screen " + (mc.screen == null ? "none" : mc.screen.getClass().getSimpleName()));
    }

    private static void finish(Minecraft mc) {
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
