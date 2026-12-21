package IGoByJake.orefishfarm.forge;

import IGoByJake.orefishfarm.data.FishMatch;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.crafting.AbstractIngredient;
import net.minecraftforge.common.crafting.IIngredientSerializer;
import org.jetbrains.annotations.Nullable;

/** Recipe ingredient {@code orefishfarm:fish} on Forge (see {@link FishMatch}). */
public class ForgeFishIngredient extends AbstractIngredient {
    private final FishMatch match;

    public ForgeFishIngredient(FishMatch match) {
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
    public IIngredientSerializer<? extends Ingredient> getSerializer() {
        return SERIALIZER;
    }

    @Override
    public JsonElement toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("type", FishMatch.ID.toString());
        return this.match.toJson(o);
    }

    public static final IIngredientSerializer<ForgeFishIngredient> SERIALIZER = new IIngredientSerializer<>() {
        @Override
        public ForgeFishIngredient parse(JsonObject o) {
            return new ForgeFishIngredient(FishMatch.fromJson(o));
        }

        @Override
        public ForgeFishIngredient parse(FriendlyByteBuf buf) {
            return new ForgeFishIngredient(FishMatch.read(buf));
        }

        @Override
        public void write(FriendlyByteBuf buf, ForgeFishIngredient i) {
            i.match.write(buf);
        }
    };
}
