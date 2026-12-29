package IGoByJake.orefishfarm.data;

import IGoByJake.orefishfarm.OreFishFarm;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What the recipe ingredient {@code orefishfarm:fish} matches: a live fish (in a bucket), optionally of a species,
 * with genes. Each loader wraps this in its own custom-ingredient class; it works anywhere a recipe reads a normal
 * ingredient (crafting, Create, other mods). Every field but "type" is optional:
 * <pre>
 * { "type": "orefishfarm:fish",
 *   "species": "orefishfarm:ironpaima"  or  "#orefishfarm:ore_fish",   (any fish when left out)
 *   "genes": ["orefishfarm:mutagenic"],      the fish must have all of these
 *   "none_of": ["somemod:gene"],             and none of these
 *   "habitat": "orefishfarm:heated" }        and live in this habitat
 * </pre>
 * On Fabric the recipe also needs {@code "fabric:type": "orefishfarm:fish"} next to "type".
 * Crafting gives the empty bucket back. Item tags can't see a fish's genes, which is why this exists.
 */
public record FishMatch(@Nullable Item species, @Nullable TagKey<Item> speciesTag, List<Identifier> genes,
                        List<Identifier> noneOf, @Nullable Identifier habitat) {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(OreFishFarm.MODID, "fish");

    /** The same fields as a codec (recipes are read with codecs from Minecraft 1.20.2 on). */
    public static final com.mojang.serialization.MapCodec<FishMatch> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec(i -> i.group(
            com.mojang.serialization.Codec.STRING.optionalFieldOf("species").forGetter(m -> m.species() != null
                    ? java.util.Optional.of(String.valueOf(BuiltInRegistries.ITEM.getKey(m.species())))
                    : m.speciesTag() != null ? java.util.Optional.of("#" + m.speciesTag().location()) : java.util.Optional.empty()),
            Identifier.CODEC.listOf().optionalFieldOf("genes", List.of()).forGetter(FishMatch::genes),
            Identifier.CODEC.listOf().optionalFieldOf("none_of", List.of()).forGetter(FishMatch::noneOf),
            Identifier.CODEC.optionalFieldOf("habitat").forGetter(m -> java.util.Optional.ofNullable(m.habitat()))
    ).apply(i, (species, genes, noneOf, habitat) -> {
        Item item = null;
        TagKey<Item> tag = null;
        if (species.isPresent()) {
            String sp = species.get();
            if (sp.startsWith("#")) tag = TagKey.create(Registries.ITEM, Identifier.parse(sp.substring(1)));
            else item = BuiltInRegistries.ITEM.getValue(Identifier.parse(sp));
        }
        return new FishMatch(item, tag, genes, noneOf, habitat.orElse(null));
    }));

    public boolean test(@Nullable ItemStack stack) {
        if (stack == null || !FishData.isBucketed(stack)) return false;
        FishData.Fish f = FishData.fish(stack);
        if (f == null) return false;
        if (this.species != null && f.item() != this.species) return false;
        if (this.speciesTag != null && !new ItemStack(f.item()).is(this.speciesTag)) return false;
        if (this.habitat != null && !FishData.habitats(f).contains(this.habitat)) return false;
        if (!FishGenes.hasAll(stack, this.genes)) return false;
        for (Identifier g : this.noneOf) if (FishGenes.hasGene(stack, g)) return false;
        return true;
    }

    /** What JEI and recipe books show: each matching species, in a bucket, carrying the genes asked for. */
    public List<ItemStack> items() {
        List<ItemStack> out = new ArrayList<>();
        for (FishData.Fish f : FishData.allFish()) {
            if (this.species != null && f.item() != this.species) continue;
            if (this.speciesTag != null && !new ItemStack(f.item()).is(this.speciesTag)) continue;
            if (this.habitat != null && !FishData.habitats(f).contains(this.habitat)) continue;
            ItemStack s = FishData.bucketOf(f);
            out.add(FishGenes.withGenes(s, this.genes));
        }
        return out;
    }

    /** The fields (not "type"), added to {@code o}. */
    public JsonObject toJson(JsonObject o) {
        if (this.species != null) o.addProperty("species", String.valueOf(BuiltInRegistries.ITEM.getKey(this.species)));
        if (this.speciesTag != null) o.addProperty("species", "#" + this.speciesTag.location());
        if (!this.genes.isEmpty()) o.add("genes", array(this.genes));
        if (!this.noneOf.isEmpty()) o.add("none_of", array(this.noneOf));
        if (this.habitat != null) o.addProperty("habitat", this.habitat.toString());
        return o;
    }

    public static FishMatch fromJson(JsonObject o) {
        Item species = null;
        TagKey<Item> tag = null;
        if (o.has("species")) {
            String s = GsonHelper.getAsString(o, "species");
            if (s.startsWith("#")) tag = TagKey.create(Registries.ITEM, Identifier.parse(s.substring(1)));
            else species = BuiltInRegistries.ITEM.getValue(Identifier.parse(s));
        }
        Identifier hab = o.has("habitat") ? FishData.habitatId(Identifier.parse(GsonHelper.getAsString(o, "habitat"))) : null;
        return new FishMatch(species, tag, ids(o, "genes"), ids(o, "none_of"), hab);
    }

    public static FishMatch read(FriendlyByteBuf buf) {
        Item species = buf.readBoolean() ? BuiltInRegistries.ITEM.getValue(buf.readIdentifier()) : null;
        TagKey<Item> tag = buf.readBoolean() ? TagKey.create(Registries.ITEM, buf.readIdentifier()) : null;
        List<Identifier> g = readIds(buf);
        List<Identifier> n = readIds(buf);
        Identifier hab = buf.readBoolean() ? buf.readIdentifier() : null;
        return new FishMatch(species, tag, g, n, hab);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(this.species != null);
        if (this.species != null) buf.writeIdentifier(BuiltInRegistries.ITEM.getKey(this.species));
        buf.writeBoolean(this.speciesTag != null);
        if (this.speciesTag != null) buf.writeIdentifier(this.speciesTag.location());
        writeIds(buf, this.genes);
        writeIds(buf, this.noneOf);
        buf.writeBoolean(this.habitat != null);
        if (this.habitat != null) buf.writeIdentifier(this.habitat);
    }

    private static JsonArray array(List<Identifier> ids) {
        JsonArray a = new JsonArray();
        ids.forEach(id -> a.add(id.toString()));
        return a;
    }

    private static List<Identifier> ids(JsonObject o, String key) {
        List<Identifier> out = new ArrayList<>();
        if (o.has(key)) for (JsonElement e : GsonHelper.getAsJsonArray(o, key)) out.add(Identifier.parse(e.getAsString()));
        return out;
    }

    /** What recipe screens show: these fish in their own buckets, not a bare Fish Bucket. */
    public net.minecraft.world.item.crafting.display.SlotDisplay display() {
        return new net.minecraft.world.item.crafting.display.SlotDisplay.Composite(items().stream()
                .<net.minecraft.world.item.crafting.display.SlotDisplay>map(s -> new net.minecraft.world.item.crafting.display.SlotDisplay.ItemStackSlotDisplay(net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(s))).toList());
    }

    private static List<Identifier> readIds(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<Identifier> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(buf.readIdentifier());
        return out;
    }

    private static void writeIds(FriendlyByteBuf buf, java.util.Collection<Identifier> ids) {
        buf.writeVarInt(ids.size());
        for (Identifier id : ids) buf.writeIdentifier(id);
    }
}
