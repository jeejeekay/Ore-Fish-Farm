package IGoByJake.orefishfarm.compat.jei;

import IGoByJake.orefishfarm.OreFishFarm;
import IGoByJake.orefishfarm.Registry;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import java.util.List;
import IGoByJake.orefishfarm.compat.RecipeText;
import IGoByJake.orefishfarm.compat.TankRecipes;

/**
 * Layout shared by the three pages: fish slot(s) on the left, the food that runs the tank under them, an arrow,
 * then the result, with the chance (or FE/t) written under the arrow.
 */
public final class TankCategories {
    private TankCategories() {}

    static final Identifier TEX = Identifier.fromNamespaceAndPath(OreFishFarm.MODID, "textures/gui/tank.png");
    static final int W = 130, H = 52;

    abstract static class Base<T> implements IRecipeCategory<T> {
        protected final IDrawable background;
        protected final IDrawable icon;
        protected final IDrawable slot;
        protected final IDrawable arrow;

        Base(IGuiHelper gui, ItemLike iconItem) {
            this.background = gui.createBlankDrawable(W, H);
            this.icon = gui.createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(iconItem));
            this.slot = gui.getSlotDrawable();
            this.arrow = gui.createDrawable(TEX, 176, 62, 22, 15);
        }

        public int getWidth() { return W; }

        public int getHeight() { return H; }

        @SuppressWarnings("removal")
        public IDrawable getBackground() { return this.background; }

        @Override
        public IDrawable getIcon() { return this.icon; }

        protected void text(GuiGraphicsExtractor g, Component c, int x, int y) {
            g.text(Minecraft.getInstance().font, c, x, y, 0xFF404040, false);
        }

        protected void centred(GuiGraphicsExtractor g, Component c, int cx, int y) {
            var font = Minecraft.getInstance().font;
            g.text(font, c, cx - font.width(c) / 2, y, 0xFF404040, false);
        }

        protected static String pct(float chance) { return RecipeText.pct(chance); }
    }

    // ---- Fish Tank: fish (+ food) -> product, every growth timer
    static class ProductCategory extends Base<TankRecipes.Product> {
        static List<Component> dropNotes(TankRecipes.Product r) { return RecipeText.dropNotes(r); }

        ProductCategory(IGuiHelper gui) { super(gui, Registry.FISH_TANK.get()); }

        @Override public RecipeType<TankRecipes.Product> getRecipeType() { return OreFishJei.PRODUCT; }

        @Override public Component getTitle() { return Component.translatable("jei.orefishfarm.fish_tank"); }

        @Override
        public void setRecipe(IRecipeLayoutBuilder b, TankRecipes.Product r, IFocusGroup focuses) {
            // fish -> product, centred across the page
            b.addSlot(RecipeIngredientRole.INPUT, 28, 8).setBackground(this.slot, -1, -1).addItemStack(r.fish());
            var out = b.addSlot(RecipeIngredientRole.OUTPUT, 86, 8).setBackground(this.slot, -1, -1).addItemStacks(r.product());
            if (r.drop() != null && !dropNotes(r).isEmpty()) out.addRichTooltipCallback((view, tips) -> tips.addAll(dropNotes(r)));
        }

        @Override
        public void draw(TankRecipes.Product r, IRecipeSlotsView v, GuiGraphicsExtractor g, double mx, double my) {
            this.arrow.draw(g, 54, 8);
            centred(g, RecipeText.growth(r), W / 2, 30);
            if (r.drop() != null) { // the first condition on the page; all of them in the tooltip
                List<Component> notes = dropNotes(r);
                if (!notes.isEmpty()) centred(g, notes.get(0), W / 2, 42);
            }
        }
    }

    // ---- Breeding Tank: fish + fish (+ food) -> baby or hybrid, X% per bite
    static class BreedingCategory extends Base<TankRecipes.Breeding> {
        BreedingCategory(IGuiHelper gui) { super(gui, Registry.FISH_TANK.get().asItem()); }

        @Override public RecipeType<TankRecipes.Breeding> getRecipeType() { return OreFishJei.BREEDING; }

        @Override public Component getTitle() { return Component.translatable("jei.orefishfarm.breeding_tank"); }

        @Override
        public void setRecipe(IRecipeLayoutBuilder b, TankRecipes.Breeding r, IFocusGroup focuses) {
            // parent + parent -> baby (or either baby), centred across the page
            b.addSlot(RecipeIngredientRole.INPUT, 8, 8).setBackground(this.slot, -1, -1).addItemStack(r.a());
            b.addSlot(RecipeIngredientRole.INPUT, 34, 8).setBackground(this.slot, -1, -1).addItemStack(r.b());
            for (int i = 0; i < r.results().size(); i++)
                b.addSlot(RecipeIngredientRole.OUTPUT, (r.results().size() == 1 ? 98 : 88) + i * 20, 8).setBackground(this.slot, -1, -1).addItemStack(r.results().get(i));
        }

        @Override
        public void draw(TankRecipes.Breeding r, IRecipeSlotsView v, GuiGraphicsExtractor g, double mx, double my) {
            g.text(net.minecraft.client.Minecraft.getInstance().font, "+", 27, 12, 0xFF404040, false);
            this.arrow.draw(g, 58, 8);
            centred(g, RecipeText.breedLine(r), W / 2, 30);
            if (!r.genes().isEmpty()) centred(g, RecipeText.genes(r.genes()), W / 2, 42); // the genes the baby must inherit
        }
    }

    // ---- Power Tank: power fish (+ food) -> FE/t
    static class PowerCategory extends Base<TankRecipes.Power> {
        PowerCategory(IGuiHelper gui) { super(gui, Registry.CHARGE_HARVESTER.get()); }

        @Override public RecipeType<TankRecipes.Power> getRecipeType() { return OreFishJei.POWER; }

        @Override public Component getTitle() { return Component.translatable("jei.orefishfarm.power_tank"); }

        @Override
        public void setRecipe(IRecipeLayoutBuilder b, TankRecipes.Power r, IFocusGroup focuses) {
            b.addSlot(RecipeIngredientRole.INPUT, 28, 8).setBackground(this.slot, -1, -1).addItemStack(r.fish());
        }

        @Override
        public void draw(TankRecipes.Power r, IRecipeSlotsView v, GuiGraphicsExtractor g, double mx, double my) {
            this.arrow.draw(g, 54, 8);
            text(g, Component.literal("⚡ " + r.fePerTick() + " FE/t"), 82, 12);
            centred(g, Component.translatable("jei.orefishfarm.while_eating"), W / 2, 30);
        }
    }
}
