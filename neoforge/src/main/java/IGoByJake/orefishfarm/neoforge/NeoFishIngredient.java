package IGoByJake.orefishfarm.neoforge;

import IGoByJake.orefishfarm.data.FishMatch;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import net.neoforged.neoforge.common.crafting.IngredientType;

import java.util.function.Supplier;
import java.util.stream.Stream;

/** Recipe ingredient {@code orefishfarm:fish} on NeoForge (see {@link FishMatch}). */
public record NeoFishIngredient(FishMatch match) implements ICustomIngredient {
    static Supplier<IngredientType<NeoFishIngredient>> TYPE;
    public static final MapCodec<NeoFishIngredient> CODEC = FishMatch.CODEC.xmap(NeoFishIngredient::new, NeoFishIngredient::match);

    @Override
    public boolean test(ItemStack stack) {
        return this.match.test(stack);
    }

    @Override
    public Stream<net.minecraft.core.Holder<net.minecraft.world.item.Item>> items() {
        return this.match.items().stream().map(ItemStack::getItemHolder).distinct();
    }

    @Override
    public net.minecraft.world.item.crafting.display.SlotDisplay display() {
        return this.match.display();
    }

    /** Not just "is it this item": the fish and its genes count. */
    @Override
    public boolean isSimple() {
        return false;
    }

    @Override
    public IngredientType<?> getType() {
        return TYPE.get();
    }
}
