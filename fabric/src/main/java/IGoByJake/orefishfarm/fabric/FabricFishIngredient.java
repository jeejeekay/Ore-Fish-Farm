package IGoByJake.orefishfarm.fabric;

import IGoByJake.orefishfarm.data.FishMatch;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredient;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredientSerializer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Recipe ingredient {@code orefishfarm:fish} on Fabric (written with "fabric:type"; see {@link FishMatch}). */
public record FabricFishIngredient(FishMatch match) implements CustomIngredient {
    public static final Serializer SERIALIZER = new Serializer();

    @Override
    public boolean test(ItemStack stack) {
        return this.match.test(stack);
    }

    @Override
    public java.util.stream.Stream<net.minecraft.core.Holder<net.minecraft.world.item.Item>> getMatchingItems() {
        return this.match.items().stream().map(ItemStack::getItemHolder).distinct();
    }

    @Override
    public net.minecraft.world.item.crafting.display.SlotDisplay toDisplay() {
        return this.match.display();
    }

    @Override
    public boolean requiresTesting() {
        return true;
    }

    @Override
    public CustomIngredientSerializer<?> getSerializer() {
        return SERIALIZER;
    }

    public static final class Serializer implements CustomIngredientSerializer<FabricFishIngredient> {
        @Override
        public ResourceLocation getIdentifier() {
            return FishMatch.ID;
        }

        private static final MapCodec<FabricFishIngredient> CODEC = FishMatch.CODEC.xmap(FabricFishIngredient::new, FabricFishIngredient::match);
        private static final StreamCodec<RegistryFriendlyByteBuf, FabricFishIngredient> STREAM = StreamCodec.of(
                (buf, i) -> i.match.write(buf), buf -> new FabricFishIngredient(FishMatch.read(buf)));

        @Override
        public MapCodec<FabricFishIngredient> getCodec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, FabricFishIngredient> getPacketCodec() {
            return STREAM;
        }
    }
}
