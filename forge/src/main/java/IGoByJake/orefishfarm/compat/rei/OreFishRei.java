package IGoByJake.orefishfarm.compat.rei;

import IGoByJake.orefishfarm.FishBucketItem;
import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.Registry;
import IGoByJake.orefishfarm.compat.RecipeText;
import IGoByJake.orefishfarm.compat.TankRecipes;
import IGoByJake.orefishfarm.data.FishData;
import IGoByJake.orefishfarm.tackle.Tackle;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.REIRuntime;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Label;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.registry.entry.EntryRegistry;
import me.shedaniel.rei.api.client.util.ClientEntryStacks;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.comparison.ItemComparatorRegistry;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.forge.REIPluginClient;
import me.shedaniel.rei.plugin.client.BuiltinClientPlugin;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * REI pages, the same as the JEI ones (see compat.jei.OreFishJei): what each fish drops in a Fish Tank and how often,
 * what two fish breed into, how much power a power fish makes, what each tackle piece catches, the info pages and a
 * Fish Bucket per species. Only loaded when REI is installed (REI finds it by its annotation). On a server the fish
 * list can arrive after REI has loaded its plugins, so the pages are added then ({@link #lateRecipes}).
 */
@REIPluginClient
public class OreFishRei implements REIClientPlugin {
    static final CategoryIdentifier<Product> PRODUCT = CategoryIdentifier.of(OreFishFarm.MODID, "fish_tank");
    static final CategoryIdentifier<Breeding> BREEDING = CategoryIdentifier.of(OreFishFarm.MODID, "breeding_tank");
    static final CategoryIdentifier<Power> POWER = CategoryIdentifier.of(OreFishFarm.MODID, "power_tank");
    static final CategoryIdentifier<TackleBonus> TACKLE = CategoryIdentifier.of(OreFishFarm.MODID, "tackle");

    /** REI has run its display registration at least once (so late pages can go straight in). */
    private static boolean registered;
    private static boolean added, tackleAdded;

    // ---- the four displays (inputs/outputs are what R and U look up)

    static final class Product extends BasicDisplay {
        final TankRecipes.Product r;
        Product(TankRecipes.Product r) {
            super(List.of(EntryIngredients.of(r.fish())), List.of(EntryIngredients.ofItemStacks(r.product())));
            this.r = r;
        }
        @Override public CategoryIdentifier<?> getCategoryIdentifier() { return PRODUCT; }
    }

    static final class Breeding extends BasicDisplay {
        final TankRecipes.Breeding r;
        Breeding(TankRecipes.Breeding r) {
            super(List.of(EntryIngredients.of(r.a()), EntryIngredients.of(r.b())), r.results().stream().map(EntryIngredients::of).toList());
            this.r = r;
        }
        @Override public CategoryIdentifier<?> getCategoryIdentifier() { return BREEDING; }
    }

    static final class Power extends BasicDisplay {
        final TankRecipes.Power r;
        Power(TankRecipes.Power r) {
            super(List.of(EntryIngredients.of(r.fish())), List.of());
            this.r = r;
        }
        @Override public CategoryIdentifier<?> getCategoryIdentifier() { return POWER; }
    }

    static final class TackleBonus extends BasicDisplay {
        final RecipeText.TacklePage p;
        TackleBonus(RecipeText.TacklePage p) {
            super(List.of(EntryIngredients.of(p.tackle())), List.of(EntryIngredients.of(new ItemStack(p.bonus().fish()))));
            this.p = p;
        }
        @Override public CategoryIdentifier<?> getCategoryIdentifier() { return TACKLE; }
    }

    // ---- registration

    @Override
    public void registerCategories(CategoryRegistry reg) {
        reg.add(new ProductCategory(), new BreedingCategory(), new PowerCategory(), new TackleCategory());
        EntryStack<ItemStack> tank = EntryStacks.of(Registry.FISH_TANK.get());
        reg.addWorkstations(PRODUCT, tank);
        reg.addWorkstations(BREEDING, tank);
        reg.addWorkstations(POWER, EntryStacks.of(Registry.CHARGE_HARVESTER.get()), tank);
        reg.addWorkstations(TACKLE, EntryStacks.of(net.minecraft.world.item.Items.FISHING_ROD));
    }

    @Override
    public void registerDisplays(DisplayRegistry reg) {
        registered = true;
        added = false;
        tackleAdded = false;
        RecipeText.infoPages().forEach((item, key) -> BuiltinClientPlugin.getInstance().registerInformation(
                EntryStacks.of(item), new ItemStack(item).getHoverName(), l -> { l.add(Component.translatable("jei.orefishfarm.info." + key)); return l; }));
        lateRecipes();
        lateTackle();
    }

    /** Each species' Fish Bucket is its own entry. */
    @Override
    public void registerItemComparators(ItemComparatorRegistry reg) {
        reg.register((ctx, stack) -> {
            var t = stack.getTag();
            return t != null && t.contains(FishBucketItem.KEY) ? t.getString(FishBucketItem.KEY).hashCode() : 0L;
        }, Registry.FISH_BUCKET.get());
    }

    @Override
    public void registerEntries(EntryRegistry reg) {
        addBuckets(reg);
    }

    /** Fish Buckets for data-pack fish that aren't in the creative tab. */
    private static void addBuckets(EntryRegistry reg) {
        if (!FishData.loaded()) return;
        List<EntryStack<?>> list = new ArrayList<>();
        for (ItemStack s : FishData.extraBuckets()) {
            EntryStack<ItemStack> e = EntryStacks.of(s);
            if (!reg.alreadyContain(e)) list.add(e);
        }
        if (!list.isEmpty()) reg.addEntriesAfter(null, list);
    }

    /** Adds the tank pages once the fish list is here (called by FishData when it arrives). */
    public static void lateRecipes() {
        if (!registered || added || !FishData.loaded()) return;
        added = true;
        DisplayRegistry reg = DisplayRegistry.getInstance();
        TankRecipes.products().forEach(r -> reg.add(new Product(r)));
        TankRecipes.breeding().forEach(r -> reg.add(new Breeding(r)));
        TankRecipes.power().forEach(r -> reg.add(new Power(r)));
        addBuckets(EntryRegistry.getInstance());
    }

    /** Adds the tackle pages and the fish "needs tackle" info once the tackle data is here (called by Tackle). */
    public static void lateTackle() {
        if (!registered || tackleAdded || !Tackle.loaded()) return;
        tackleAdded = true;
        var pages = RecipeText.tacklePages();
        DisplayRegistry reg = DisplayRegistry.getInstance();
        pages.forEach(p -> reg.add(new TackleBonus(p)));
        RecipeText.tackleInfo(pages).forEach((fish, lines) -> BuiltinClientPlugin.getInstance().registerInformation(
                EntryStacks.of(fish), new ItemStack(fish).getHoverName(), l -> { l.addAll(lines); return l; }));
    }

    // ---- categories: the same layouts as JEI (fish on the left, arrow, result, a line or two of text under it)

    static final int W = 130, PAD = 4;

    private static Label text(Rectangle b, Component c, int y) {
        return Widgets.createLabel(new Point(b.getCenterX(), b.y + PAD + y), c).centered().noShadow().color(0xFF404040, 0xFFBBBBBB);
    }

    private static Point at(Rectangle b, int x, int y) {
        return new Point(b.x + PAD + x, b.y + PAD + y);
    }

    abstract static class Base<T extends BasicDisplay> implements DisplayCategory<T> {
        private final Renderer icon;
        private final String key;
        private final int height;
        Base(net.minecraft.world.level.ItemLike icon, String key, int height) {
            this.icon = EntryStacks.of(icon);
            this.key = key;
            this.height = height;
        }
        @Override public Component getTitle() { return Component.translatable("jei.orefishfarm." + this.key); }
        @Override public Renderer getIcon() { return this.icon; }
        @Override public int getDisplayHeight() { return this.height + 2 * PAD; }
        @Override public int getDisplayWidth(T d) { return W + 2 * PAD; }
    }

    static final class ProductCategory extends Base<Product> {
        ProductCategory() { super(Registry.FISH_TANK.get(), "fish_tank", 56); }
        @Override public CategoryIdentifier<? extends Product> getCategoryIdentifier() { return PRODUCT; }

        @Override
        public List<Widget> setupDisplay(Product d, Rectangle b) {
            var r = d.r;
            List<Widget> w = new ArrayList<>();
            w.add(Widgets.createRecipeBase(b));
            w.add(Widgets.createSlot(at(b, 28, 8)).entries(EntryIngredients.of(r.fish())).markInput());
            List<Component> notes = RecipeText.dropNotes(r);
            EntryIngredient out = EntryIngredients.ofItemStacks(r.product());
            if (!notes.isEmpty()) out = out.map(e -> ClientEntryStacks.setTooltipProcessor(e, (st, tip) -> { tip.addAllTexts(notes); return tip; }));
            w.add(Widgets.createSlot(at(b, 86, 8)).entries(out).markOutput());
            w.add(Widgets.createArrow(at(b, 52, 8)));
            w.add(text(b, RecipeText.growth(r), 30));
            for (int i = 0; i < notes.size(); i++) w.add(text(b, notes.get(i), 42 + i * 10));
            return w;
        }
    }

    static final class BreedingCategory extends Base<Breeding> {
        BreedingCategory() { super(Registry.FISH_TANK.get(), "breeding_tank", 52); }
        @Override public CategoryIdentifier<? extends Breeding> getCategoryIdentifier() { return BREEDING; }

        @Override
        public List<Widget> setupDisplay(Breeding d, Rectangle b) {
            var r = d.r;
            List<Widget> w = new ArrayList<>();
            w.add(Widgets.createRecipeBase(b));
            w.add(Widgets.createSlot(at(b, 8, 8)).entries(EntryIngredients.of(r.a())).markInput());
            w.add(Widgets.createLabel(at(b, 27, 12), Component.literal("+")).leftAligned().noShadow().color(0xFF404040, 0xFFBBBBBB));
            w.add(Widgets.createSlot(at(b, 34, 8)).entries(EntryIngredients.of(r.b())).markInput());
            w.add(Widgets.createArrow(at(b, 56, 8)));
            for (int i = 0; i < r.results().size(); i++)
                w.add(Widgets.createSlot(at(b, (r.results().size() == 1 ? 98 : 88) + i * 20, 8)).entries(EntryIngredients.of(r.results().get(i))).markOutput());
            w.add(text(b, RecipeText.breedLine(r), 30));
            if (!r.genes().isEmpty()) w.add(text(b, RecipeText.genes(r.genes()), 42));
            return w;
        }
    }

    static final class PowerCategory extends Base<Power> {
        PowerCategory() { super(Registry.CHARGE_HARVESTER.get(), "power_tank", 42); }
        @Override public CategoryIdentifier<? extends Power> getCategoryIdentifier() { return POWER; }

        @Override
        public List<Widget> setupDisplay(Power d, Rectangle b) {
            var r = d.r;
            List<Widget> w = new ArrayList<>();
            w.add(Widgets.createRecipeBase(b));
            w.add(Widgets.createSlot(at(b, 28, 8)).entries(EntryIngredients.of(r.fish())).markInput());
            w.add(Widgets.createArrow(at(b, 52, 8)));
            w.add(Widgets.createLabel(at(b, 82, 12), Component.literal("⚡ " + r.fePerTick() + " FE/t")).leftAligned().noShadow().color(0xFF404040, 0xFFBBBBBB));
            w.add(text(b, Component.translatable("jei.orefishfarm.while_eating"), 30));
            return w;
        }
    }

    static final class TackleCategory extends Base<TackleBonus> {
        TackleCategory() { super(net.minecraft.world.item.Items.FISHING_ROD, "tackle", 42); }
        @Override public CategoryIdentifier<? extends TackleBonus> getCategoryIdentifier() { return TACKLE; }

        @Override
        public List<Widget> setupDisplay(TackleBonus d, Rectangle b) {
            var p = d.p;
            List<Widget> w = new ArrayList<>();
            w.add(Widgets.createRecipeBase(b));
            w.add(Widgets.createSlot(at(b, 6, 6)).entries(EntryIngredients.ofItemStacks(RecipeText.rods(p.bonus().liquid()))));
            w.add(Widgets.createSlot(at(b, 26, 6)).entries(EntryIngredients.of(p.tackle())).markInput());
            w.add(Widgets.createArrow(at(b, 54, 6)));
            w.add(Widgets.createSlot(at(b, 98, 6)).entries(EntryIngredients.of(new ItemStack(p.bonus().fish()))).markOutput());
            w.add(text(b, RecipeText.where(p.bonus()), 30));
            return w;
        }
    }
}
