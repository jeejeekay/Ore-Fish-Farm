package IGoByJake.orefishfarm.data;

import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.animal.fish.TropicalFish;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A tropical fish's pattern and colours, kept on the stack the way Minecraft keeps them on its bucket. A fish that has none
 * (the creative bucket, a fish from a recipe) gets a wild one when it goes into a tank or pipe, as Minecraft does when such a
 * bucket is emptied; without it they would all look the same.
 */
public final class Variety {
    private Variety() {}

    private static boolean tropical(ItemStack stack) {
        return stack.is(Items.TROPICAL_FISH) || stack.is(Items.TROPICAL_FISH_BUCKET);
    }

    public static boolean has(ItemStack stack) {
        return stack.has(DataComponents.TROPICAL_FISH_PATTERN);
    }

    public static void set(ItemStack stack, TropicalFish.Variant v) {
        stack.set(DataComponents.TROPICAL_FISH_PATTERN, v.pattern());
        stack.set(DataComponents.TROPICAL_FISH_BASE_COLOR, v.baseColor());
        stack.set(DataComponents.TROPICAL_FISH_PATTERN_COLOR, v.patternColor());
    }

    /** Gives a tropical fish without a pattern a wild one: true if it did. Nine in ten are one of the 22 named kinds, like wild ones. */
    public static boolean ensure(ItemStack stack, RandomSource random) {
        if (!tropical(stack) || has(stack)) return false;
        var named = TropicalFish.COMMON_VARIANTS;
        var patterns = TropicalFish.Pattern.values();
        DyeColor[] colors = DyeColor.values();
        set(stack, random.nextFloat() < 0.9F ? named.get(random.nextInt(named.size()))
                : new TropicalFish.Variant(patterns[random.nextInt(patterns.length)], colors[random.nextInt(colors.length)], colors[random.nextInt(colors.length)]));
        return true;
    }

    /** A tropical baby looks like one of its parents. */
    static void inherit(ItemStack baby, ItemStack a, ItemStack b, RandomSource random) {
        if (!tropical(baby)) return;
        ItemStack from = !tropical(a) || tropical(b) && random.nextBoolean() ? b : a;
        if (tropical(from)) copy(from, baby);
    }

    private static void copy(ItemStack from, ItemStack to) {
        if (!has(from)) return;
        to.set(DataComponents.TROPICAL_FISH_PATTERN, from.get(DataComponents.TROPICAL_FISH_PATTERN));
        to.set(DataComponents.TROPICAL_FISH_BASE_COLOR, from.get(DataComponents.TROPICAL_FISH_BASE_COLOR));
        to.set(DataComponents.TROPICAL_FISH_PATTERN_COLOR, from.get(DataComponents.TROPICAL_FISH_PATTERN_COLOR));
    }
}
