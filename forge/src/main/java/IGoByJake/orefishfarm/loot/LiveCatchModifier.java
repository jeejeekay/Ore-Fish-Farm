package IGoByJake.orefishfarm.loot;

import IGoByJake.orefishfarm.data.FishData;
import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;

import java.util.function.Supplier;

/**
 * Live catches: when any fishing (water, lava, void, any mod's) pulls up a tank fish and the angler carries the
 * bucket of a habitat it can live in (a water bucket for water fish, a lava bucket for heated fish, a Void Bucket
 * for void fish; the liquid being fished first when a fish has several), the fish comes up alive in it and that
 * bucket is used up; it gets its stats and genes then, including
 * any "wild_genes" tied to the liquid it came out of. Without one it is a plain fish.
 * Runs on every loot table; it only does anything when a fishing bobber is the one looting.
 */
public class LiveCatchModifier extends LootModifier {
    public static final Supplier<Codec<LiveCatchModifier>> CODEC = Suppliers.memoize(() -> RecordCodecBuilder.create(i ->
            codecStart(i).apply(i, LiveCatchModifier::new)));

    public LiveCatchModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
        Entity e = ctx.getParamOrNull(LootContextParams.THIS_ENTITY);
        if (!(e instanceof FishingHook hook)) return loot;
        Player player = hook.getPlayerOwner();
        if (player == null) return loot;
        for (int i = 0; i < loot.size(); i++) {
            ItemStack s = loot.get(i);
            if (FishData.isBucketed(s)) continue;
            FishData.Fish f = FishData.fish(s);
            if (f == null) continue;
            String liquid = liquid(ctx, hook);
            // The buckets it can come up in: the habitat that looks like the liquid being fished first.
            java.util.List<net.minecraft.resources.ResourceLocation> homes = new java.util.ArrayList<>(FishData.habitats(f));
            homes.sort(java.util.Comparator.comparingInt(h -> FishData.habitat(h).look().equals(liquid) ? 0 : 1));
            for (net.minecraft.resources.ResourceLocation home : homes) {
                if (!takeOne(player.getInventory(), FishData.habitat(home))) continue;
                ItemStack live = FishData.bucketOf(f);
                IGoByJake.orefishfarm.FishBucketItem.setHabitat(live, home);
                IGoByJake.orefishfarm.data.FishGenes.ensure(live, ctx.getRandom(), liquid);
                loot.set(i, live);
                break;
            }
        }
        return loot;
    }

    /**
     * The liquid being fished ("water", "lava", "void"), for genes only a fish from that liquid gets: from the table
     * when it is a fishing table, else whatever the bobber sits in (a Salvage Fishing dive hands its catch over
     * under its own table id).
     */
    @org.jetbrains.annotations.Nullable
    private static String liquid(LootContext ctx, FishingHook hook) {
        String l = TackleModifier.liquidOf(ctx.getQueriedLootTableId());
        if (l != null) return l;
        net.minecraft.core.BlockPos pos = hook.blockPosition();
        for (net.minecraft.core.BlockPos p : new net.minecraft.core.BlockPos[]{pos, pos.below()}) {
            net.minecraft.world.level.material.FluidState f = hook.level().getFluidState(p);
            if (f.is(net.minecraft.tags.FluidTags.LAVA)) return "lava";
            if (f.is(net.minecraft.tags.FluidTags.WATER)) return "water";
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

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC.get();
    }
}
