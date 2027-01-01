package IGoByJake.orefishfarm.compat;

import IGoByJake.orefishfarm.data.FishGenes;
import IGoByJake.orefishfarm.fishing.OreFishingHook;
import IGoByJake.orefishfarm.tackle.Tackle;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Text and lists shared by the JEI and REI pages (no recipe-viewer classes here, so either can load it alone). */
public final class RecipeText {
    private RecipeText() {}

    /** One tackle bonus: the tackle piece and what it catches where. */
    public record TacklePage(ItemStack tackle, Tackle.Bonus bonus) {}

    public static String pct(float chance) {
        float p = chance * 100;
        return p >= 10 || p == Math.round(p) ? String.valueOf(Math.round(p)) : String.format("%.1f", p);
    }

    /** "every 20 seconds". */
    public static Component growth(TankRecipes.Product r) {
        return Component.translatable("jei.orefishfarm.per_food", new java.text.DecimalFormat("0.#").format(r.growthTicks() / 20.0));
    }

    /** "Baby: 50%", "Either baby: 30%", "Hybrid: 10%". */
    public static Component breedLine(TankRecipes.Breeding r) {
        return Component.translatable(r.hybrid() ? "jei.orefishfarm.hybrid" : r.results().size() > 1 ? "jei.orefishfarm.mixed" : "jei.orefishfarm.baby", pct(r.chance()));
    }

    /** "Needs gene: Charged, Hot Blooded", each gene in its colour. */
    public static Component genes(List<ResourceLocation> genes) {
        MutableComponent c = Component.translatable("jei.orefishfarm.needs_genes");
        for (int i = 0; i < genes.size(); i++) {
            ResourceLocation gene = genes.get(i);
            c.append(i == 0 ? " " : ", ").append(FishGenes.geneName(gene).copy().withStyle(st -> st.withColor(FishGenes.color(gene))));
        }
        return c;
    }

    /** For a weighted drop: "Needs gene: ..." and "Fed: ..." where the entry asks for them. */
    public static List<Component> dropNotes(TankRecipes.Product r) {
        List<Component> out = new ArrayList<>();
        var d = r.drop();
        if (d == null) return out;
        if (!d.traits().isEmpty()) out.add(genes(d.traits()));
        if (d.food() != null) {
            Component food = d.food().startsWith("#") ? Component.literal(d.food())
                    : new ItemStack(BuiltInRegistries.ITEM.getValue(ResourceLocation.parse(d.food()))).getHoverName();
            out.add(Component.translatable("jei.orefishfarm.needs_food", food));
        }
        return out;
    }

    /** Every bonus of every tackle piece, sorted by tackle. */
    public static List<TacklePage> tacklePages() {
        List<TacklePage> out = new ArrayList<>();
        for (Map.Entry<Item, List<Tackle.Bonus>> e : Tackle.all().entrySet())
            for (Tackle.Bonus b : e.getValue()) out.add(new TacklePage(new ItemStack(e.getKey()), b));
        out.sort(java.util.Comparator.comparing((TacklePage p) -> String.valueOf(BuiltInRegistries.ITEM.getKey(p.tackle().getItem()))));
        return out;
    }

    /** What fishes in this liquid: the lava or void tackle for those, a plain rod for water or no liquid. */
    public static List<ItemStack> rods(String liquid) {
        List<ItemStack> out = new ArrayList<>();
        if ("lava".equals(liquid) || "void".equals(liquid)) {
            var tag = "lava".equals(liquid) ? IGoByJake.orefishfarm.tackle.Tackle.LAVA_TACKLE : IGoByJake.orefishfarm.tackle.Tackle.VOID_TACKLE;
            BuiltInRegistries.ITEM.getTagOrEmpty(tag).forEach(h -> out.add(new ItemStack(h.value())));
        }
        if (out.isEmpty()) out.add(new ItemStack(Items.FISHING_ROD));
        return out;
    }

    /** "Water · 6%", "Overworld · Lava · 6%". */
    public static Component where(Tackle.Bonus b) {
        var c = Component.empty();
        if (b.dimension() != null) c.append(dimName(b.dimension())).append(" · ");
        c.append(Component.translatable("jei.orefishfarm.liquid." + (b.liquid() == null ? "any" : b.liquid())));
        return c.append(" · " + pct(b.chance()) + "%");
    }

    private static Component dimName(ResourceLocation dim) {
        String key = "dimension." + dim.getNamespace() + "." + dim.getPath();
        if (net.minecraft.locale.Language.getInstance().has(key)) return Component.translatable(key);
        String p = dim.getPath().replace('_', ' ');
        return Component.literal(Character.toUpperCase(p.charAt(0)) + p.substring(1));
    }

    /** The info pages: item → lang key suffix ("jei.orefishfarm.info.<key>"). */
    public static Map<net.minecraft.world.level.ItemLike, String> infoPages() {
        Map<net.minecraft.world.level.ItemLike, String> m = new java.util.LinkedHashMap<>();
        m.put(IGoByJake.orefishfarm.Registry.FISH_TANK.get(), "fish_tank");
        m.put(IGoByJake.orefishfarm.Registry.CHARGE_HARVESTER.get(), "charge_harvester");
        m.put(IGoByJake.orefishfarm.Registry.BRINE_FLAKES.get(), "habitat_food");
        m.put(IGoByJake.orefishfarm.Registry.EMBER_PELLETS.get(), "habitat_food");
        m.put(IGoByJake.orefishfarm.Registry.VOID_FLAKES.get(), "habitat_food");
        if (IGoByJake.orefishfarm.Registry.ACID_FLAKES != null) m.put(IGoByJake.orefishfarm.Registry.ACID_FLAKES.get(), "habitat_food");
        m.put(IGoByJake.orefishfarm.Registry.FISH_BONE.get(), "fish_bone");
        m.put(IGoByJake.orefishfarm.Registry.OBSIDIAN_SINKER.get(), "obsidian_sinker");
        m.put(IGoByJake.orefishfarm.Registry.FISH_BUCKET.get(), "fish_bucket");
        m.put(IGoByJake.orefishfarm.Registry.CHORUS_FLOAT.get(), "chorus_float");
        m.put(IGoByJake.orefishfarm.Registry.VOID_BUCKET.get(), "void_bucket");
        return m;
    }

    /** "Needs the Squid Spinner on the rod: Water · 6%" lines per fish that tackle unlocks. */
    public static Map<Item, List<Component>> tackleInfo(List<TacklePage> pages) {
        Map<Item, List<Component>> lines = new java.util.LinkedHashMap<>();
        for (TacklePage p : pages)
            lines.computeIfAbsent(p.bonus().fish(), k -> new ArrayList<>(List.of(Component.translatable("jei.orefishfarm.info.fishing"))))
                    .add(p.tackle().is(Items.FISHING_ROD) ? Component.translatable("jei.orefishfarm.info.any_rod", where(p.bonus()))
                            : Component.translatable("jei.orefishfarm.info.needs_tackle", p.tackle().getHoverName(), where(p.bonus())));
        for (TacklePage p : pages) // the planets' fish: void fishing takes a Chorus Float or another mod
            if ("void".equals(p.bonus().liquid()) && p.tackle().is(Items.FISHING_ROD)) lines.get(p.bonus().fish()).add(Component.translatable("jei.orefishfarm.info.void_fishing"));
        return lines;
    }
}
