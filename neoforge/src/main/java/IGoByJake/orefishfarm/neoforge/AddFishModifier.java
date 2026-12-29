package IGoByJake.orefishfarm.neoforge;

import IGoByJake.orefishfarm.loot.FishingLoot;
import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

import java.util.List;
import java.util.function.Supplier;

/**
 * Lets ordinary fishing catch some of this mod's fish (see {@link FishingLoot#addFish}). The list lives in
 * data/orefishfarm/loot_modifiers/fish_in_fishing.json, so a pack can change or empty it.
 */
public class AddFishModifier extends LootModifier {
    static final Codec<FishingLoot.Entry> ENTRY = RecordCodecBuilder.create(i -> i.group(
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(FishingLoot.Entry::item),
            Codec.floatRange(0, 1).fieldOf("chance").forGetter(FishingLoot.Entry::chance)
    ).apply(i, FishingLoot.Entry::new));

    public static final Supplier<MapCodec<AddFishModifier>> CODEC = Suppliers.memoize(() -> RecordCodecBuilder.mapCodec(i ->
            codecStart(i).and(ENTRY.listOf().fieldOf("fish").forGetter(m -> m.fish)).apply(i, AddFishModifier::new)));

    private final List<FishingLoot.Entry> fish;

    public AddFishModifier(java.util.Optional<net.minecraft.core.Holder<LootItemCondition>> condition, int priority, List<FishingLoot.Entry> fish) {
        super(condition, priority);
        this.fish = fish;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
        return FishingLoot.addFish(this.fish, loot, ctx);
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC.get();
    }
}
