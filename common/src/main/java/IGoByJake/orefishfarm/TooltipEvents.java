package IGoByJake.orefishfarm;

import IGoByJake.orefishfarm.data.FishData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Tag-driven tooltip lines, so they work for any item a pack makes a fish. */
public final class TooltipEvents {
    private TooltipEvents() {}

    /** Swaps a fish's plain stat line (FishGenes.tooltip) for the drawn stat bars. */
    /** Called with a tooltip's lines and pictures (Forge/NeoForge: when they are gathered for drawing). */
    public static void swapStatBars(net.minecraft.world.item.ItemStack stack,
                                    java.util.List<com.mojang.datafixers.util.Either<net.minecraft.network.chat.FormattedText, net.minecraft.world.inventory.tooltip.TooltipComponent>> list) {
        if (!FishData.loaded() || !IGoByJake.orefishfarm.data.FishGenes.has(stack)) return;
        FishData.Fish fish = FishData.fish(stack);
        if (fish == null) return;
        var stats = IGoByJake.orefishfarm.data.FishGenes.shownStats(fish);
        Component marker = IGoByJake.orefishfarm.data.StatBars.marker(stack, stats);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).left().map(marker::equals).orElse(false)) {
                list.set(i, com.mojang.datafixers.util.Either.right(IGoByJake.orefishfarm.data.StatBars.of(stack, stats)));
                return;
            }
        }
    }

    /** "Habitat: Water", the line a live fish's tooltip shows (the tank screen finds it by its key). */
    public static net.minecraft.network.chat.MutableComponent habitatLine(net.minecraft.resources.Identifier habitat) {
        return Component.translatable(HABITAT_KEY, FishData.habitatName(habitat)).withStyle(ChatFormatting.AQUA);
    }

    /** "Habitat: Water, Heated" for a fish that can live in more than one. */
    public static net.minecraft.network.chat.MutableComponent habitatLine(java.util.List<net.minecraft.resources.Identifier> habitats) {
        net.minecraft.network.chat.MutableComponent names = Component.empty();
        for (int i = 0; i < habitats.size(); i++) {
            if (i > 0) names.append(", ");
            names.append(FishData.habitatName(habitats.get(i)));
        }
        return Component.translatable(HABITAT_KEY, names).withStyle(ChatFormatting.AQUA);
    }

    public static final String HABITAT_KEY = "tooltip.orefishfarm.habitat";

    /** What this mod's own open screen adds to the tooltip it is drawing right now (a wrong-tank warning, what a pipe's fish is doing); else null. */
    @org.jetbrains.annotations.Nullable
    public static java.util.function.BiConsumer<net.minecraft.world.item.ItemStack, java.util.List<Component>> screenNote;

    /** Adds this mod's lines to an item's tooltip (each loader calls it from its tooltip event). */
    public static void addLines(net.minecraft.world.item.ItemStack stack, java.util.List<Component> lines) {
        ownLines(stack, lines);
        if (screenNote != null) screenNote.accept(stack, lines);
    }

    private static void ownLines(net.minecraft.world.item.ItemStack stack, java.util.List<Component> lines) {
        // Lava/void tackle: only fishes there (any item in the tags, so packs can add their own)
        if (stack.is(IGoByJake.orefishfarm.tackle.Tackle.LAVA_TACKLE))
            lines.add(Component.translatable("tooltip.orefishfarm.lava_tackle").withStyle(ChatFormatting.GOLD));
        if (stack.is(IGoByJake.orefishfarm.tackle.Tackle.VOID_TACKLE))
            lines.add(Component.translatable("tooltip.orefishfarm.void_tackle").withStyle(ChatFormatting.LIGHT_PURPLE));
        // Minecraft's own items (water and lava buckets as habitat kits, cod as food...) get no lines from this mod, but
        // a live fish in its bucket (a bucket of cod) shows its stats like any other; a newborn says how to take it out.
        net.minecraft.resources.Identifier itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (itemId != null && "minecraft".equals(itemId.getNamespace()) && !(FishData.loaded() && (FishData.isBucketed(stack) || IGoByJake.orefishfarm.data.FishGenes.has(stack)))) {
            if (IGoByJake.orefishfarm.data.FishGenes.isNewborn(stack))
                lines.add(Component.translatable("tooltip.orefishfarm.newborn").withStyle(ChatFormatting.YELLOW));
            return;
        }
        FishData.Fish fish = FishData.loaded() ? FishData.fish(stack) : null;
        if (fish != null && fish.makesPower()) {
            lines.add(Component.literal("⚡ ").withStyle(ChatFormatting.YELLOW)
                    .append(Component.translatable("tooltip.orefishfarm.power_fish_amount", FishData.powerPerTick(fish)).withStyle(ChatFormatting.GOLD)));
        } else if (stack.is(FishItem.POWER_FISH)) {
            lines.add(Component.literal("⚡ ").withStyle(ChatFormatting.YELLOW)
                    .append(Component.translatable("tooltip.orefishfarm.power_fish").withStyle(ChatFormatting.GOLD)));
        }
        // Habitat: only on a fish in a bucket (a live fish); the tank screen adds its wrong-habitat warning to this line.
        if (fish != null && stack.getItem() instanceof net.minecraft.world.item.BucketItem) {
            lines.add(habitatLine(FishData.habitats(fish)));
        }
        net.minecraft.resources.Identifier foodHab = FishData.loaded() ? FishData.foodHabitat(stack) : null;
        if (foodHab != null) {
            lines.add(Component.translatable("tooltip.orefishfarm.habitat_food", FishData.habitatName(foodHab)).withStyle(ChatFormatting.AQUA));
        }
        FishData.Habitat kit = FishData.loaded() ? FishData.habitatForKit(stack) : null;
        if (kit != null) {
            lines.add(Component.translatable("tooltip.orefishfarm.habitat_kit", FishData.habitatName(kit.id())).withStyle(ChatFormatting.DARK_AQUA));
        }
        if (stack.is(Registry.CHARGE_HARVESTER.get())) {
            lines.add(Component.translatable("tooltip.orefishfarm.charge_harvester").withStyle(ChatFormatting.GOLD));
        }
        if (fish != null && FishData.isHauler(fish) && stack.getItem() instanceof net.minecraft.world.item.BucketItem) {
            lines.add(Component.translatable("tooltip.orefishfarm.hauler").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        if (fish != null) IGoByJake.orefishfarm.data.FishGenes.tooltip(stack, lines, IGoByJake.orefishfarm.data.FishGenes.shownStats(fish));
        if (stack.is(FishItem.HYBRID_FISH)) {
            lines.add(Component.literal("❤ ").withStyle(ChatFormatting.LIGHT_PURPLE)
                    .append(Component.translatable("tooltip.orefishfarm.hybrid_fish").withStyle(ChatFormatting.DARK_PURPLE)));
        }
    }
}
