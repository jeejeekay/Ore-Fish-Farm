package IGoByJake.orefishfarm.neoforge;

import IGoByJake.orefishfarm.data.FishMatch;
import com.mojang.serialization.Codec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.IngredientType;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;
import java.util.stream.Stream;

/** Recipe ingredient {@code orefishfarm:fish} on NeoForge (see {@link FishMatch}). */
public class NeoFishIngredient extends Ingredient {
    static Supplier<IngredientType<NeoFishIngredient>> TYPE;
    public static final Codec<NeoFishIngredient> CODEC = FishMatch.CODEC.xmap(NeoFishIngredient::new, i -> i.match);

    private final FishMatch match;

    public NeoFishIngredient(FishMatch match) {
        super(Stream.empty(), () -> TYPE.get());
        this.match = match;
    }

    @Override
    public boolean test(@Nullable ItemStack stack) {
        return this.match.test(stack);
    }

    @Override
    public ItemStack[] getItems() {
        return this.match.items().toArray(ItemStack[]::new);
    }

    @Override
    public boolean isEmpty() {
        return false;
    }

    @Override
    public boolean isSimple() {
        return false;
    }

    @Override
    public boolean synchronizeWithContents() {
        return false;
    }
}
