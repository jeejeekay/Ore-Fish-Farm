package IGoByJake.orefishfarm.fabric;

import IGoByJake.orefishfarm.data.FishMatch;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredient;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredientSerializer;
import net.minecraft.network.FriendlyByteBuf;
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
    public List<ItemStack> getMatchingStacks() {
        return this.match.items();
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

        @Override
        public FabricFishIngredient read(JsonObject json) {
            return new FabricFishIngredient(FishMatch.fromJson(json));
        }

        @Override
        public void write(JsonObject json, FabricFishIngredient ingredient) {
            ingredient.match.toJson(json);
        }

        @Override
        public FabricFishIngredient read(FriendlyByteBuf buf) {
            return new FabricFishIngredient(FishMatch.read(buf));
        }

        @Override
        public void write(FriendlyByteBuf buf, FabricFishIngredient ingredient) {
            ingredient.match.write(buf);
        }
    }
}
