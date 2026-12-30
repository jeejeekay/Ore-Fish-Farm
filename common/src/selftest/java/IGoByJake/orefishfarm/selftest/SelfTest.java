package IGoByJake.orefishfarm.selftest;

import IGoByJake.orefishfarm.FishBucketItem;
import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.block.TankBlockEntity;
import IGoByJake.orefishfarm.data.FishData;
import IGoByJake.orefishfarm.data.FishGenes;
import IGoByJake.orefishfarm.platform.Platform;
import IGoByJake.orefishfarm.platform.items.IItemHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Checks run on a real dedicated server by the build, never part of the released jar. The loader's selftest glue
 * starts them on the first server tick when the server runs with {@code -Dorefishfarm.selftest=true}; they write
 * {@code selftest.txt} and stop the server. They catch what a port breaks without a compile error: registration,
 * data files and recipes the loader can't read, the loot changes, the tank's inventory, the loader's mixins and
 * events.
 */
public final class SelfTest {
    private static final List<String> LINES = new ArrayList<>();
    private static boolean failed, ran;

    private SelfTest() {}

    public static boolean wanted() {
        return System.getProperty("orefishfarm.selftest") != null && !ran;
    }

    public static void check(String what, boolean ok, String detail) {
        LINES.add((ok ? "PASS " : "FAIL ") + what + (detail == null || detail.isEmpty() ? "" : " (" + detail + ")"));
        if (!ok) failed = true;
    }

    /** Loader-specific checks on a placed fish tank (its inventory as other mods see it). */
    public interface TankCheck {
        void run(ServerLevel level, BlockPos tank);
    }

    private static int waited;

    /** An empty server keeps no chunks loaded since 1.21.9: the ones used here are held first (mobs and drops are only found in loaded ones). */
    private static boolean ready(MinecraftServer server) {
        var level = server.overworld();
        boolean all = true;
        for (int x = -1; x <= 3; x++) for (int z = -1; z <= 3; z++) {
            if (waited == 0) level.setChunkForced(x, z, true);
            all &= level.isPositionEntityTicking(new BlockPos(x * 16 + 8, 64, z * 16 + 8));
        }
        return waited++ > 5 && all || waited > 1200;
    }

    public static void run(MinecraftServer server, ServerPlayer angler, TankCheck loaderChecks) {
        if (!ready(server)) return;
        ran = true;
        try {
            checks(server, angler, loaderChecks);
        } catch (Throwable t) {
            java.io.StringWriter w = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(w));
            check("no exception", false, w.toString());
        }
        LINES.add(failed ? "RESULT FAIL" : "RESULT PASS");
        try {
            Files.write(Path.of("selftest.txt"), LINES);
        } catch (java.io.IOException e) {
            e.printStackTrace();
        }
        LINES.forEach(l -> System.out.println("[selftest] " + l));
        server.halt(false);
    }

    private static void checks(MinecraftServer server, ServerPlayer angler, TankCheck loaderChecks) {
        ServerLevel level = server.overworld();
        check("loader " + Platform.get().loader(), true, "");

        // registration
        for (String id : new String[]{"ironpaima", "glass_eel", "fish_bucket", "fish_tank", "pipe_tank", "void_bucket"})
            check("item orefishfarm:" + id, BuiltInRegistries.ITEM.containsKey(OreFishFarm.id(id)), "");
        check("no void liquid", !BuiltInRegistries.BLOCK.containsKey(OreFishFarm.id("void_liquid")) && !BuiltInRegistries.FLUID.containsKey(OreFishFarm.id("void_liquid")), "");
        check("void bucket holds no liquid", !(Registry.VOID_BUCKET.get() instanceof net.minecraft.world.item.BucketItem), "");
        check("creative tab", BuiltInRegistries.CREATIVE_MODE_TAB.containsKey(OreFishFarm.id("main")), "");

        // data files
        check("fish files loaded", FishData.loaded() && FishData.allFish().size() >= 10, FishData.allFish().size() + " fish");
        check("config file", Files.exists(Platform.get().configDir().resolve("orefishfarm-common.toml")), "");

        try {
            check("pipes of a world from an older Minecraft are read", oldPipesCarryOver(server), "");
        } catch (Exception e) {
            check("pipes of a world from an older Minecraft are read", false, e.toString());
        }

        // drop tables (their format changed in 26.3)
        for (var b : List.of(Registry.FISH_TANK.get(), Registry.PIPE_TANK.get())) {
            var drops = net.minecraft.world.level.block.Block.getDrops(b.defaultBlockState(), level, net.minecraft.core.BlockPos.ZERO, null, null, net.minecraft.world.item.ItemStack.EMPTY);
            check("breaking " + BuiltInRegistries.BLOCK.getKey(b).getPath() + " drops it", drops.size() == 1 && drops.get(0).is(b.asItem()), drops.toString());
        }
        var voids = server.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, OreFishFarm.id("gameplay/void_fishing/minecraft/the_end")));
        int most = 0;
        for (int i = 0; i < 300; i++)
            for (var got : voids.getRandomItems(new net.minecraft.world.level.storage.loot.LootParams.Builder(level).create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.EMPTY))) most = Math.max(most, got.getCount());
        check("void fishing in the End gives up to several of an item", most > 1, "most " + most);

        // recipes, including the loader-specific keys (conditions, the partial-NBT ingredient, c:/forge: tags)
        for (String id : new String[]{"raw/ironpaima", "fish/glass_from_glass_eel_bucket", "squid_spinner", "iron_ingot_from_nuggets", "pipe_tank"}) {
            Optional<? extends Recipe<?>> r = server.getRecipeManager().byKey(recipe(id)).map(h -> h.value());
            check("recipe orefishfarm:" + id, r.isPresent(), "");
        }
        server.getRecipeManager().byKey(recipe("fish/glass_from_glass_eel_bucket")).ifPresent(r -> {
            var ing = r.value().placementInfo().ingredients().get(0);
            check("fish bucket ingredient matches its fish", ing.test(FishBucketItem.of(Registry.GLASS_EEL.get())), "");
            check("fish bucket ingredient refuses other fish", !ing.test(FishBucketItem.of(Registry.IRONPAIMA.get())), "");
        });

        // mobs (their attributes must be registered, or making one throws)
        Entity fish = Registry.IRONPAIMA_MOB.get().create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
        check("fish mob", fish != null, "");
        Entity data = Registry.DATA_FISH_MOB.get().create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
        check("data fish mob", data != null, data == null ? "" : data.getClass().getSimpleName());

        // a fish tank: its block entity, and its inventory taking a live water fish
        level.getChunk(0, 0);
        BlockPos tank = new BlockPos(2, level.getMinY() + 80, 2);
        level.setBlock(tank, Registry.FISH_TANK.get().defaultBlockState(), 3);
        check("fish tank block entity", level.getBlockEntity(tank) instanceof TankBlockEntity,
                String.valueOf(level.getBlockEntity(tank) == null ? null : level.getBlockEntity(tank).getClass().getSimpleName()));
        check("fish tank block entity is the loader's", level.getBlockEntity(tank) != null && level.getBlockEntity(tank).getClass() != TankBlockEntity.class, "");
        check("fish bucket item is the loader's", Registry.FISH_BUCKET.get().getClass() != FishBucketItem.class, Registry.FISH_BUCKET.get().getClass().getSimpleName());
        IItemHandler h = Platform.get().itemHandler(level, tank, Direction.UP);
        check("fish tank inventory", h != null && h.getSlots() > 0, h == null ? "" : h.getSlots() + " slots");
        FishData.Fish waterFish = FishData.allFish().stream().filter(f -> f.habitat().equals(FishData.WATER)).findFirst().orElse(null);
        if (h != null && waterFish != null) {
            ItemStack live = FishData.bucketOf(waterFish);
            check("fish tank takes a live fish", h.insertItem(0, live, true).isEmpty(), String.valueOf(BuiltInRegistries.ITEM.getKey(waterFish.item())));
        }
        loaderChecks.run(level, tank);
        level.setBlock(tank, Blocks.AIR.defaultBlockState(), 3);

        check("void habitat's bucket", FishData.habitat(OreFishFarm.id("void")).bucket() == Registry.VOID_BUCKET.get(), "");

        // fishing: our fish in ordinary catches, and alive in the angler's water bucket (the loot changes)
        angler.setPos(2.5, level.getMinY() + 90, 2.5);
        angler.getInventory().clearContent();
        angler.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.FISHING_ROD));
        FishingHook hook = new FishingHook(angler, level, 0, 0);
        var table = server.reloadableRegistries().getLootTable(BuiltInLootTables.FISHING);
        LootParams params = IGoByJake.orefishfarm.fishing.OreFishingHook.fishingParams(level, hook, angler.getMainHandItem(), angler, 0);
        int ours = 0, marked = 0;
        ItemStack caught = ItemStack.EMPTY;
        for (int i = 0; i < 3000; i++)
            for (ItemStack s : table.getRandomItems(params)) {
                if (OreFishFarm.MODID.equals(BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace())) ours++;
                if (IGoByJake.orefishfarm.fishing.LiveCatch.marked(s)) {
                    marked++;
                    if (s.getItem() instanceof IGoByJake.orefishfarm.FishItem) caught = s;
                }
            }
        check("our fish in ordinary fishing", ours > 30, ours + " in 3000 catches");
        check("fish caught alive without a bucket (to fly out as mobs)", marked > 0 && !caught.isEmpty(), marked + " marked");
        // Thrown out of the water it is the fish itself, flying like the item, with no fall damage.
        if (!caught.isEmpty()) flingCheck(level, caught, "ore fish");
        for (int i = 0; i < 9; i++) angler.getInventory().setItem(9 + i, new ItemStack(Items.WATER_BUCKET));
        int alive = 0;
        for (int i = 0; i < 3000 && alive == 0; i++)
            for (ItemStack s : table.getRandomItems(params)) if (s.getItem() instanceof FishBucketItem || FishData.isBucketed(s)) alive++;
        check("caught alive in a water bucket", alive > 0, "");
        flingCheck(level, new ItemStack(Items.COD), "cod");
        flingCheck(level, new ItemStack(Items.SALMON), "salmon");
        flingCheck(level, new ItemStack(Registry.SLIME_SNAIL.get()), "slime snail");

        // babies: the plain fish item with stats in its tank; only breeding puts one there; a pipe takes it out dead
        level.setBlock(tank, Registry.FISH_TANK.get().defaultBlockState(), 3);
        h = Platform.get().itemHandler(level, tank, Direction.UP);
        check("tank placed again for the baby checks", level.getBlockEntity(tank) instanceof TankBlockEntity && h != null, "");
        if (level.getBlockEntity(tank) instanceof TankBlockEntity tbe && h != null) {
            ItemStack baby = new ItemStack(Items.COD);
            IGoByJake.orefishfarm.data.FishGenes.ensure(baby, level.getRandom());
            ItemStack untouched = baby.copy();
            IGoByJake.orefishfarm.data.StackData.edit(baby, t -> t.getCompoundOrEmpty(IGoByJake.orefishfarm.data.FishGenes.KEY).putBoolean("Newborn", true));
            check("changing a fish leaves its copies alone", IGoByJake.orefishfarm.data.FishGenes.isNewborn(baby) && !IGoByJake.orefishfarm.data.FishGenes.isNewborn(untouched), "");
            check("tank refuses a plain fish item from outside", !h.insertItem(0, new ItemStack(Items.COD), true).isEmpty(), "");
            boolean in = tbe.controllerOrSelf().insertFishAnywhere(baby.copy());
            check("newborn fish item sits in the tank", in, "");
            // by hand: a click, a shift-click and a number key each give a plain fish item; the right bucket keeps it alive
            FakeHands.newbornByHand(level, angler, tbe, baby);
            tbe.controllerOrSelf().insertFishAnywhere(baby.copy());
            ItemStack outBaby = tbe.pipeTakeFish(new ItemStack(Items.COD), false);
            check("pipe takes a newborn out as a plain fish item", outBaby.is(Items.COD) && outBaby.getComponentsPatch().isEmpty(), String.valueOf(outBaby.getComponentsPatch()));
            ItemStack adult = new ItemStack(Items.COD_BUCKET);
            IGoByJake.orefishfarm.data.FishGenes.ensure(adult, level.getRandom());
            {
                // growing up: 29 minutes do nothing, the 30th gives 1 level, and it stops at the potential
                ItemStack g = new ItemStack(Items.COD_BUCKET);
                String haul = IGoByJake.orefishfarm.data.FishGenes.HAUL;
                do {
                    g = new ItemStack(Items.COD_BUCKET);
                    IGoByJake.orefishfarm.data.FishGenes.ensure(g, level.getRandom());
                } while (IGoByJake.orefishfarm.data.FishGenes.potential(g, haul) < IGoByJake.orefishfarm.data.FishGenes.level(g, haul) + 2);
                int was = IGoByJake.orefishfarm.data.FishGenes.level(g, haul), top = IGoByJake.orefishfarm.data.FishGenes.potential(g, haul);
                IGoByJake.orefishfarm.data.FishGenes.grow(g, 29 * 1200, level.getRandom());
                int at29 = IGoByJake.orefishfarm.data.FishGenes.level(g, haul);
                IGoByJake.orefishfarm.data.FishGenes.grow(g, 1200, level.getRandom());
                int at30 = IGoByJake.orefishfarm.data.FishGenes.level(g, haul);
                for (int i = 0; i < 12; i++) IGoByJake.orefishfarm.data.FishGenes.grow(g, 30 * 1200, level.getRandom());
                int end = IGoByJake.orefishfarm.data.FishGenes.level(g, haul);
                check("fish grow 1 level per half hour up to their potential", at29 == was && at30 == was + 1 && end == top, was + " " + at29 + " " + at30 + " " + end + "/" + top);
            }
            check("bucket of cod filter matches any bucket of cod", FishData.sameKind(adult, new ItemStack(Items.COD_BUCKET)), "");
            check("raw cod filter doesn't match a bucket of cod", !FishData.sameKind(adult, new ItemStack(Items.COD)), "");
            boolean put = tbe.controllerOrSelf().insertFishAnywhere(adult.copy());
            // the world save: the tank read back from its own data keeps the fish and its stats
            var regs = server.registryAccess();
            TankBlockEntity again = Platform.get().newTank(tank, level.getBlockState(tank));
            again.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, regs, tbe.saveWithoutMetadata(regs)));
            boolean kept = false;
            for (int i = 0; i < TankBlockEntity.FISH; i++) kept |= ItemStack.matches(again.fishStack(i), adult);
            check("tank keeps its fish and their stats through a save", kept, "");
            ItemStack outAdult = tbe.pipeTakeFish(new ItemStack(Items.COD_BUCKET), false);
            check("pipe takes a bucketed fish out with its stats", put && outAdult.is(Items.COD_BUCKET) && IGoByJake.orefishfarm.data.FishGenes.has(outAdult), String.valueOf(outAdult));
        }
        level.setBlock(tank, Blocks.AIR.defaultBlockState(), 3);
        hook.discard();
        newIn110(level);

        lavaCheck(server, level, angler);

        // tackle on a rod: its wear stays with it through a save
        ItemStack rod = new ItemStack(Items.FISHING_ROD), piece = new ItemStack(Registry.SQUID_SPINNER.get());
        piece.setDamageValue(5);
        IGoByJake.orefishfarm.tackle.Tackle.set(rod, piece);
        ItemStack rodAgain = IGoByJake.orefishfarm.data.StackData.load(IGoByJake.orefishfarm.data.StackData.save(rod, server.registryAccess()), server.registryAccess());
        ItemStack back = IGoByJake.orefishfarm.tackle.Tackle.get(rodAgain);
        check("tackle stays on the rod through a save", back.is(Registry.SQUID_SPINNER.get()) && back.getDamageValue() == 5, String.valueOf(back));
        IGoByJake.orefishfarm.tackle.Tackle.set(rodAgain, ItemStack.EMPTY);
        check("tackle comes off the rod clean", rodAgain.getComponentsPatch().isEmpty(), String.valueOf(rodAgain.getComponentsPatch()));

        // config values read back
        check("config read", IGoByJake.orefishfarm.Config.GROWTH_TICKS.get() > 0, String.valueOf(IGoByJake.orefishfarm.Config.GROWTH_TICKS.get()));
        Identifier tag = OreFishFarm.id("tank_fish");
        check("tank_fish tag", BuiltInRegistries.ITEM.get(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, tag)).isPresent(), "");
    }

    /** Lava tackle: the cast bobber is swapped for ours, floats in lava, gets a bite and brings up the lava table's catch. */
    private static void lavaCheck(MinecraftServer server, ServerLevel level, ServerPlayer angler) {
        int y = level.getMinY() + 60;
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) {
            level.setBlock(new BlockPos(x, y - 1, z), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(new BlockPos(x, y, z), (x % 4 == 0 || z % 4 == 0 ? Blocks.STONE : Blocks.LAVA).defaultBlockState(), 2);
        }
        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        IGoByJake.orefishfarm.tackle.Tackle.set(rod, new ItemStack(Registry.OBSIDIAN_SINKER.get()));
        angler.getInventory().clearContent();
        angler.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, rod);
        angler.setPos(2.5, y + 2, 0.5);
        FishingHook cast = new FishingHook(angler, level, 0, 0);
        cast.setPos(2.5, y + 1.5, 2.5);
        cast.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        level.addFreshEntity(cast);
        FishingHook ours = angler.fishing;
        check("lava tackle casts our bobber", ours instanceof IGoByJake.orefishfarm.fishing.OreFishingHook, String.valueOf(ours));
        if (!(ours instanceof IGoByJake.orefishfarm.fishing.OreFishingHook)) return;
        int bite = -1;
        try {
            var nibble = IGoByJake.orefishfarm.fishing.OreFishingHook.class.getDeclaredField("nibble");
            nibble.setAccessible(true);
            for (int t = 0; t < 1500 && bite < 0 && !ours.isRemoved(); t++) {
                ours.tick();
                if (nibble.getInt(ours) > 0) bite = t;
            }
        } catch (ReflectiveOperationException e) {
            check("bobber's bite field", false, e.toString());
        }
        check("something bites in lava", bite >= 0, bite + " ticks");
        var near = new net.minecraft.world.phys.AABB(-20, y - 20, -20, 25, y + 60, 25);
        int before = level.getEntitiesOfClass(net.minecraft.world.entity.animal.fish.AbstractFish.class, near).size();
        int damage = ours.retrieve(rod);
        boolean inBag = false;
        for (int i = 0; i < angler.getInventory().getContainerSize(); i++) {
            ItemStack s = angler.getInventory().getItem(i);
            inBag |= !s.isEmpty() && !s.is(Items.FISHING_ROD);
        }
        var fish = level.getEntitiesOfClass(net.minecraft.world.entity.animal.fish.AbstractFish.class, near);
        check("lava catch reaches the angler", damage == 1 && (inBag || fish.size() > before), "in the inventory: " + inBag + ", flying: " + (fish.size() - before));
        fish.forEach(Entity::discard);
    }

    /** A marked catch's item entity becomes its fish mob, is lobbed high to where the item was going and lands unhurt. */
    /** 1.10.0: the snails, the slow Debris Snail, mutagenic rolls, and fish that belong to other mods staying away without them. */
    private static void newIn110(net.minecraft.server.level.ServerLevel level) {
        for (String id : new String[]{"slime_snail", "debris_snail", "anglowfish", "lazulionfish"})
            check(id + " is a fish with a file", FishData.byItem(BuiltInRegistries.ITEM.getValue(OreFishFarm.id(id))) != null, "");
        for (String[] m : new String[][]{{"desh_snapper", "ad_astra"}, {"oarstrum", "ad_astra"}, {"calorcanth", "ad_astra"}, {"shardine", "ad_astra"}, {"sturganium", "alexscaves"}})
            check(m[0] + " only with " + m[1], BuiltInRegistries.ITEM.containsKey(OreFishFarm.id(m[0])) == Platform.get().isModLoaded(m[1]), "");
        FishData.Fish snail = FishData.byItem(Registry.DEBRIS_SNAIL.get()), slime = FishData.byItem(Registry.SLIME_SNAIL.get());
        if (snail != null && slime != null) {
            check("debris snail takes 10x as long to drop and breed", FishData.slow(snail.item()) == 10F && FishData.growthTicks(snail) == 10 * IGoByJake.orefishfarm.Config.growthTicks(snail.item())
                    && Math.abs(snail.breedTime() - 10 * slime.breedTime()) < 0.01, FishData.growthTicks(snail) + " ticks, breed " + snail.breedTime() + " / " + slime.breedTime());
            check("snails crawl and feed on the bottom", FishData.crawls(new ItemStack(snail.item())) && new ItemStack(slime.item()).is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, OreFishFarm.id("bottom_feeders"))), "");
        }
        check("the acid tank needs its mod", FishData.habitatIds().contains(FishData.ACID) == Platform.get().isModLoaded("alexscaves"), "");
        check("quicreate's acid is this acid", FishData.habitatId(Identifier.fromNamespaceAndPath("quicreate", "acid")).equals(FishData.ACID), "");

        // a snail let out of its bucket: creeps over dry stone, never drowns, and goes up a wall it meets
        BlockPos at = new BlockPos(40, level.getMinY() + 40, 40);
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            level.setBlock(at.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 3);
            for (int y = 0; y < 3; y++) level.setBlock(at.offset(x, y, z), (Math.abs(x) > 0 || Math.abs(z) > 0 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
        }
        var e = FishBucketItem.release(level, FishBucketItem.of(Registry.SLIME_SNAIL.get()), at);
        double top = at.getY();
        boolean upright = true;
        if (e instanceof IGoByJake.orefishfarm.entity.OreFish f) {
            for (int i = 0; i < 1500; i++) {
                f.tick();
                top = Math.max(top, f.getY());
                upright &= f.getDeltaMovement().y < 0.2; // a stranded fish would flop
            }
            check("snail crawls up a wall", top > at.getY() + 0.3, "rose " + (top - at.getY()));
            check("snail is at home on land", f.isAlive() && f.getHealth() == f.getMaxHealth() && upright, f.getHealth() + "/" + f.getMaxHealth());
            f.discard();
        } else check("snail let out of its bucket", false, String.valueOf(e));

        // mutagenic parents: babies spread wider than plain ones
        net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(110);
        double[] spread = new double[2];
        for (int k = 0; k < 2; k++) {
            ItemStack a = FishBucketItem.of(Registry.IRONPAIMA.get()), b = a.copy();
            FishGenes.setStats(a, new int[]{5, 5, 5, 5, 5}, new int[]{5, 5, 5, 5, 5});
            FishGenes.setStats(b, new int[]{5, 5, 5, 5, 5}, new int[]{5, 5, 5, 5, 5});
            FishGenes.setGenes(a, k == 0 ? java.util.List.of() : java.util.List.of(FishGenes.MUTAGENIC));
            FishGenes.setGenes(b, java.util.List.of());
            double sum = 0, sq = 0;
            int n = 4000;
            for (int i = 0; i < n; i++) {
                ItemStack baby = FishBucketItem.of(Registry.IRONPAIMA.get());
                FishGenes.inherit(baby, a, b, random);
                double p = FishGenes.potential(baby, FishGenes.STATS.get(0));
                sum += p;
                sq += p * p;
            }
            spread[k] = Math.sqrt(sq / n - sum / n * sum / n);
        }
        check("a mutagenic parent's babies vary more", spread[1] > spread[0] * 1.05, spread[0] + " plain, " + spread[1] + " mutagenic");
    }

    private static void flingCheck(net.minecraft.server.level.ServerLevel level, ItemStack fishItem, String name) {
        ItemStack thrown = fishItem.copy();
        thrown.setCount(1);
        IGoByJake.orefishfarm.fishing.LiveCatch.mark(thrown);
        double y = level.getMaxY() - 30;
        net.minecraft.world.entity.item.ItemEntity drop = new net.minecraft.world.entity.item.ItemEntity(level, 2.5, y, 2.5, thrown);
        drop.setDeltaMovement(0.3, 0.4, 0);
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(-8, y - 60, -8, 24, level.getMaxY(), 24);
        level.addFreshEntity(drop);
        var mobs = level.getEntitiesOfClass(net.minecraft.world.entity.animal.fish.AbstractFish.class, box, IGoByJake.orefishfarm.fishing.LiveCatch::flying);
        net.minecraft.world.entity.animal.fish.AbstractFish mob = mobs.isEmpty() ? null : mobs.get(0);
        boolean noItem = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box).isEmpty();
        check(name + " caught alive flies out as the mob", mob != null && noItem && mob.getDeltaMovement().x > 0.1 && mob.getDeltaMovement().y > 0.5,
                mob == null ? "no flying fish mob" : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString());
        if (mob == null) return;
        if (mob instanceof IGoByJake.orefishfarm.entity.OreFish && IGoByJake.orefishfarm.data.FishGenes.has(fishItem)) {
            ItemStack scooped = mob.getBucketItemStack();
            mob.saveToBucketTag(scooped);
            boolean same = IGoByJake.orefishfarm.data.FishGenes.genes(scooped).equals(IGoByJake.orefishfarm.data.FishGenes.genes(fishItem));
            for (String stat : IGoByJake.orefishfarm.data.FishGenes.STATS)
                same &= IGoByJake.orefishfarm.data.FishGenes.level(scooped, stat) == IGoByJake.orefishfarm.data.FishGenes.level(fishItem, stat)
                        && IGoByJake.orefishfarm.data.FishGenes.potential(scooped, stat) == IGoByJake.orefishfarm.data.FishGenes.potential(fishItem, stat);
            check(name + " keeps the stats it was caught with when scooped", same, "");
        }
        // Fly it like the server would: no player near, so it aims where the item was going (3 blocks on, same height),
        // goes up high and comes down there.
        double top = y;
        int ticks = 0;
        for (int t = 0; t < 60 && IGoByJake.orefishfarm.fishing.LiveCatch.flying(mob); t++) {
            IGoByJake.orefishfarm.fishing.LiveCatch.tick(level);
            if (!IGoByJake.orefishfarm.fishing.LiveCatch.flying(mob)) break;
            mob.tick();
            top = Math.max(top, mob.getY());
            ticks++;
            if (mob.getY() <= y && t > 5) break;
        }
        check(name + " lobbed high and comes down where it was going", top > y + 2.5 && Math.abs(mob.getX() - 5.5) < 0.5 && Math.abs(mob.getY() - y) < 0.6,
                String.format(java.util.Locale.ROOT, "top +%.1f, at x %.2f y %+.2f after %d ticks", top - y, mob.getX(), mob.getY() - y, ticks));
        check(name + " takes no fall damage", mob.getHealth() == mob.getMaxHealth() && mob.fallDistance < 3F, mob.getHealth() + "/" + mob.getMaxHealth() + ", fall " + mob.fallDistance);
        mob.discard();
    }

    /** Takes a newborn out through the tank's screen in every way a player can. */
    private static final class FakeHands {
        static void newbornByHand(net.minecraft.server.level.ServerLevel level, ServerPlayer player, TankBlockEntity tank, ItemStack baby) {
            TankBlockEntity c = tank.controllerOrSelf();
            tank.pipeTakeFish(new ItemStack(Items.COD), false);
            for (String how : new String[]{"click", "shift-click", "number key", "drop", "bucket"}) {
                player.getInventory().clearContent();
                c.insertFishAnywhere(baby.copy());
                var menu = (IGoByJake.orefishfarm.menu.AquariumMenu) c.createMenu(1, player.getInventory(), player);
                int slot = -1;
                for (int i = 0; i < menu.slots.size() && slot < 0; i++)
                    if (IGoByJake.orefishfarm.data.FishGenes.isNewborn(menu.slots.get(i).getItem())) slot = i;
                if (slot < 0) {
                    check("newborn shows in the tank screen", false, how);
                    return;
                }
                if (how.equals("bucket")) menu.setCarried(new ItemStack(Items.WATER_BUCKET));
                menu.clicked(slot, how.equals("number key") ? 3 : 0, switch (how) {
                    case "shift-click" -> net.minecraft.world.inventory.ContainerInput.QUICK_MOVE;
                    case "number key" -> net.minecraft.world.inventory.ContainerInput.SWAP;
                    case "drop" -> net.minecraft.world.inventory.ContainerInput.THROW;
                    default -> net.minecraft.world.inventory.ContainerInput.PICKUP;
                }, player);
                ItemStack got = menu.getCarried();
                if (how.equals("drop")) {
                    var box = player.getBoundingBox().inflate(4);
                    for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box)) {
                        if (e.getItem().is(Items.COD)) got = e.getItem();
                        e.discard();
                    }
                }
                for (int i = 0; i < player.getInventory().getContainerSize() && got.isEmpty(); i++) got = player.getInventory().getItem(i);
                boolean gone = !menu.slots.get(slot).hasItem();
                boolean ok = how.equals("bucket")
                        ? got.is(Items.COD_BUCKET) && IGoByJake.orefishfarm.data.FishGenes.has(got) && !IGoByJake.orefishfarm.data.FishGenes.isNewborn(got)
                        : ItemStack.matches(got, new ItemStack(Items.COD));
                check("newborn out of the tank by " + how, gone && ok, got + (gone ? "" : ", still in the tank"));
            }
            player.getInventory().clearContent();
        }
    }

    private static net.minecraft.resources.ResourceKey<Recipe<?>> recipe(String name) {
        return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, OreFishFarm.id(name));
    }

    /** A world from 1.21.11 or older: the End's pipe networks are read from where they were saved then. */
    private static boolean oldPipesCarryOver(net.minecraft.server.MinecraftServer server) throws Exception {
        var end = server.getLevel(net.minecraft.world.level.Level.END);
        var folder = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("DIM1/data");
        java.nio.file.Files.createDirectories(folder);
        var data = new net.minecraft.nbt.CompoundTag();
        data.putInt("NextId", 41);
        var file = new net.minecraft.nbt.CompoundTag();
        file.put("data", data);
        net.minecraft.nbt.NbtIo.writeCompressed(file, folder.resolve("orefishfarm_pipes.dat"));
        var looked = IGoByJake.orefishfarm.pipe.PipeNetworks.class.getDeclaredField("LOOKED");
        looked.setAccessible(true);
        ((java.util.Set<?>) looked.get(null)).remove(end);
        var next = IGoByJake.orefishfarm.pipe.PipeNetworks.class.getDeclaredField("nextId");
        next.setAccessible(true);
        return next.getInt(IGoByJake.orefishfarm.pipe.PipeNetworks.get(end)) == 41;
    }
}
