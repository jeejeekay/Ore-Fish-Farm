package IGoByJake.orefishfarm.neoforge;

import IGoByJake.orefishfarm.loot.FishingLoot;
import com.google.common.base.Suppliers;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

import java.util.function.Supplier;

/** A caught tank fish comes up alive in a bucket the angler carries (see {@link FishingLoot#liveCatch}). Runs on every table. */
public class LiveCatchModifier extends LootModifier {
    public static final Supplier<MapCodec<LiveCatchModifier>> CODEC = Suppliers.memoize(() -> RecordCodecBuilder.mapCodec(i ->
            codecStart(i).apply(i, LiveCatchModifier::new)));

    public LiveCatchModifier(java.util.Optional<net.minecraft.core.Holder<LootItemCondition>> condition, int priority) {
        super(condition, priority);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
        return FishingLoot.liveCatch(ctx.getQueriedLootTableId(), loot, ctx);
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC.get();
    }
}
