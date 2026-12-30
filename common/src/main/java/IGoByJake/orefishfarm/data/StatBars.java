package IGoByJake.orefishfarm.data;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * A fish's stat bars in its tooltip: one row per shown stat, 10 boxes each. Boxes up to the level are filled in the
 * stat's colour, boxes up to the potential get a grey outline, the rest are dark grey, and the row ends with
 * "level/potential". The tooltip first gets a plain {@link #marker} line; the client swaps it for this
 * (client.StatBarsTooltip draws it).
 */
public record StatBars(List<Row> rows) implements TooltipComponent {
    public record Row(String stat, int level, int potential) {}

    public static StatBars of(ItemStack stack, List<String> stats) {
        List<Row> rows = new ArrayList<>();
        for (String s : stats) rows.add(new Row(s, FishGenes.level(stack, s), FishGenes.potential(stack, s)));
        return new StatBars(rows);
    }

    /** The plain-text stand-in, "Yield 3/7 · Satiety 4/6 ...", for anything that can't draw the bars. */
    public static Component marker(ItemStack stack, List<String> stats) {
        MutableComponent c = Component.empty().withStyle(ChatFormatting.GRAY);
        for (int i = 0; i < stats.size(); i++) {
            String s = stats.get(i);
            if (i > 0) c.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY));
            c.append(Component.translatable("stat.orefishfarm." + s)).append(" " + FishGenes.level(stack, s) + "/" + FishGenes.potential(stack, s));
        }
        // What the bars need, kept on the line itself (a style field drawing ignores), so a loader without a hook that
        // knows the item stack (Fabric) can still swap this line for the bars: see fromMarker.
        StringBuilder code = new StringBuilder(MARK);
        for (String st : stats) code.append(';').append(st).append(',').append(FishGenes.level(stack, st)).append(',').append(FishGenes.potential(stack, st));
        return c.withStyle(style -> style.withInsertion(code.toString()));
    }

    private static final String MARK = "orefishfarm:statbars";

    /** The bars a {@link #marker} line stands for, or null for any other line. */
    @org.jetbrains.annotations.Nullable
    public static StatBars fromMarker(Component line) {
        return fromCode(line.getStyle().getInsertion());
    }

    /** The same for a line that was already laid out for drawing (what Minecraft makes of an item's tooltip since 26.4). */
    @org.jetbrains.annotations.Nullable
    public static StatBars fromMarker(net.minecraft.util.FormattedCharSequence line) {
        String[] code = {null};
        line.accept((i, style, c) -> {
            code[0] = style.getInsertion();
            return false; // the first letter is enough
        });
        return fromCode(code[0]);
    }

    @org.jetbrains.annotations.Nullable
    private static StatBars fromCode(@org.jetbrains.annotations.Nullable String code) {
        if (code == null || !code.startsWith(MARK)) return null;
        List<Row> rows = new ArrayList<>();
        for (String part : code.substring(MARK.length()).split(";")) {
            String[] f = part.split(",");
            if (f.length != 3) continue;
            try {
                rows.add(new Row(f[0], Integer.parseInt(f[1]), Integer.parseInt(f[2])));
            } catch (NumberFormatException ignored) {
            }
        }
        return rows.isEmpty() ? null : new StatBars(rows);
    }
}
