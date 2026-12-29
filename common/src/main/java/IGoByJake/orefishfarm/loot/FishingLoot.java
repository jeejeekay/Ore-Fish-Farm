package IGoByJake.orefishfarm.loot;

import IGoByJake.orefishfarm.data.FishData;
import IGoByJake.orefishfarm.tackle.Tackle;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * What this mod does to fishing catches, on every loader (Forge and NeoForge run these as global loot modifiers;
 * Fabric where the bobber rolls its table):
 * <ul>
 *   <li>{@link #addFish}: ordinary fishing can catch some of this mod's fish (data/orefishfarm/loot_modifiers/fish_in_fishing.json).</li>
 *   <li>{@link #tackle}: the tackle on the rod can swap the catch for a fish (see {@link Tackle}).</li>
 *   <li>{@link #liveCatch}: a caught tank fish comes up alive in the bucket of a habitat it can live in, if the angler carries one.</li>
 * </ul>
 */
public final class FishingLoot {
    private FishingLoot() {}

    public record Entry(Item item, float chance) {}

    /**
     * The fish_in_fishing list, for loaders that read it themselves (Fabric); Forge's loot modifier carries its own copy.
     */
    public static volatile List<Entry> fishInFishing = List.of();

    /** Each entry has a chance to replace the catch with its fish. */
    public static ObjectArrayList<ItemStack> addFish(List<Entry> fish, ObjectArrayList<ItemStack> loot, LootContext ctx) {
        for (Entry e : fish) {
            if (ctx.getRandom().nextFloat() < e.chance()) {
                ObjectArrayList<ItemStack> out = new ObjectArrayList<>();
                out.add(new ItemStack(e.item()));
                return out;
            }
        }
        return loot;
    }

    /**
     * The liquid a fishing table is for, or null for any other table. Besides vanilla's table and this mod's own,
     * that is a liquid's base table {@code <ns>:fishing/<liquid>} (and its per-dimension tables below it), which is
     * what Salvage Fishing's dive pools roll: {@code salvagefishing:fishing/lava} is cooked cod and salmon, and the
     * lava tackle's fish are added to it here.
     */
    @Nullable
    public static String liquidOf(@Nullable ResourceLocation table) {
        if (table == null) return null;
        String p = table.getPath();
        if (p.startsWith("gameplay/fishing")) return "water";
        if (p.contains("lava_fishing") || p.equals("fishing/lava") || p.startsWith("fishing/lava/")) return "lava";
        if (p.contains("void_fishing") || p.equals("fishing/void") || p.startsWith("fishing/void/")) return "void";
        if (p.contains("acid_fishing") || p.equals("fishing/acid") || p.startsWith("fishing/acid/")) return "acid";
        return null;
    }

    /**
     * The tackle on the rod (the loot's tool) can swap the catch for a fish: water fishing ({@code gameplay/fishing}),
     * lava fishing ({@code .../lava_fishing...}) and void fishing ({@code .../void_fishing...}) tables only, filtered by
     * the bonus's liquid and dimension.
     */
    public static ObjectArrayList<ItemStack> tackle(@Nullable ResourceLocation table, ObjectArrayList<ItemStack> loot, LootContext ctx) {
        String liquid = liquidOf(table);
        if (liquid == null) return loot;
        ItemStack rod = ctx.getOptionalParameter(LootContextParams.TOOL);
        if (rod == null) return loot;
        ResourceLocation dim = ctx.getLevel().dimension().location();
        for (Tackle.Bonus b : Tackle.bonusesAt(Tackle.get(rod), liquid, dim)) {
            if (ctx.getRandom().nextFloat() < b.chance()) {
                ObjectArrayList<ItemStack> out = new ObjectArrayList<>();
                out.add(new ItemStack(b.fish()));
                return out;
            }
        }
        return loot;
    }

    /**
     * Live catches: when any fishing (water, lava, void, any mod's) pulls up a tank fish and the angler carries the
     * bucket of a habitat it can live in (a water bucket for water fish, a lava bucket for heated fish, a Void Bucket
     * for void fish; the liquid being fished first when a fish has several), the fish comes up alive in it and that
     * bucket is used up; it gets its stats and genes then, including any "wild_genes" tied to the liquid it came out
     * of. Without one it is a plain fish. Only does anything when a fishing bobber is the one looting.
     */
    public static ObjectArrayList<ItemStack> liveCatch(@Nullable ResourceLocation table, ObjectArrayList<ItemStack> loot, LootContext ctx) {
        Entity e = ctx.getOptionalParameter(LootContextParams.THIS_ENTITY);
        if (!(e instanceof FishingHook hook)) return loot;
        Player player = hook.getPlayerOwner();
        if (player == null) return loot;
        for (int i = 0; i < loot.size(); i++) {
            ItemStack s = loot.get(i);
            if (FishData.isBucketed(s)) continue;
            FishData.Fish f = FishData.fish(s);
            if (f == null) continue;
            String liquid = liquid(table, hook);
            // The buckets it can come up in: the habitat that looks like the liquid being fished first.
            List<ResourceLocation> homes = new java.util.ArrayList<>(FishData.habitats(f));
            homes.sort(java.util.Comparator.comparingInt(h -> FishData.habitat(h).look().equals("acid".equals(liquid) ? "water" : liquid) && "acid".equals(liquid) == h.getPath().equals("acid") ? 0 : 1));
            boolean bucketed = false;
            for (ResourceLocation home : homes) {
                if (!takeOne(player.getInventory(), FishData.habitat(home))) continue;
                ItemStack live = FishData.bucketOf(f);
                IGoByJake.orefishfarm.FishBucketItem.setHabitat(live, home);
                IGoByJake.orefishfarm.data.FishGenes.ensure(live, ctx.getRandom(), liquid);
                loot.set(i, live);
                bucketed = true;
                break;
            }
            // No bucket for it: this mod's fish still come up alive, with their stats.
            // Any fish with a mob (cod, salmon, this mod's, other mods'): on its way out it becomes the fish itself, flying the same arc to the angler (LiveCatch).
            if (!bucketed && IGoByJake.orefishfarm.Config.CATCH_ALIVE.get() && IGoByJake.orefishfarm.fishing.LiveCatch.hasMob(f)) {
                if (s.getItem() instanceof IGoByJake.orefishfarm.FishItem) IGoByJake.orefishfarm.data.FishGenes.ensure(s, ctx.getRandom(), liquid);
                IGoByJake.orefishfarm.fishing.LiveCatch.mark(s);
            }
        }
        return loot;
    }

    /** All three, in the order Forge's modifiers run (the fish_in_fishing list, tackle, live catch). */
    public static ObjectArrayList<ItemStack> all(@Nullable ResourceLocation table, ObjectArrayList<ItemStack> loot, LootContext ctx) {
        if (table != null && table.equals(net.minecraft.world.level.storage.loot.BuiltInLootTables.FISHING.location())) loot = addFish(fishInFishing, loot, ctx);
        loot = tackle(table, loot, ctx);
        return liveCatch(table, loot, ctx);
    }

    /**
     * The liquid being fished ("water", "lava", "void"), for genes only a fish from that liquid gets: from the table
     * when it is a fishing table, else whatever the bobber sits in (a Salvage Fishing dive hands its catch over
     * under its own table id).
     */
    @Nullable
    private static String liquid(@Nullable ResourceLocation table, FishingHook hook) {
        String l = liquidOf(table);
        if (l != null) return l;
        BlockPos pos = hook.blockPosition();
        for (BlockPos p : new BlockPos[]{pos, pos.below()}) {
            FluidState f = hook.level().getFluidState(p);
            if (f.is(FluidTags.LAVA)) return "lava";
            if (IGoByJake.orefishfarm.fishing.OreFishingHook.isAcid(f)) return "acid";
            if (f.is(FluidTags.WATER)) return "water";
        }
        return null;
    }

    private static boolean takeOne(Inventory inv, FishData.Habitat h) {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(h.bucket())) {
                s.shrink(1);
                return true;
            }
        }
        return false;
    }
}
