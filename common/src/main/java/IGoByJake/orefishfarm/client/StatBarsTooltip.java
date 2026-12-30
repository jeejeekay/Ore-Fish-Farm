package IGoByJake.orefishfarm.client;

import IGoByJake.orefishfarm.data.FishGenes;
import IGoByJake.orefishfarm.data.StatBars;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;

/** Draws {@link StatBars}: label, 10 boxes (level filled, potential outlined, the rest dark), "level/potential". */
public class StatBarsTooltip implements ClientTooltipComponent {
    private static final int BOX_W = 6, BOX_H = 8, STEP = 7, ROW = 10;
    private static final int EMPTY = 0xFF262626, OUTLINE = 0xFFB0B0B0, LABEL = 0xFFAAAAAA, NUMBER = 0xFF8A8A8A;
    private final StatBars bars;

    public StatBarsTooltip(StatBars bars) {
        this.bars = bars;
    }

    /** A tooltip about to be drawn, with the stat line swapped for the bars. text: the words of one of vanilla's plain lines. */
    public static java.util.List<ClientTooltipComponent> swap(java.util.List<ClientTooltipComponent> lines, java.util.function.Function<ClientTextTooltip, net.minecraft.util.FormattedCharSequence> text) {
        for (int i = 0; i < lines.size(); i++) {
            StatBars bars = lines.get(i) instanceof ClientTextTooltip t ? StatBars.fromMarker(text.apply(t)) : null;
            if (bars == null) continue;
            java.util.List<ClientTooltipComponent> out = new java.util.ArrayList<>(lines);
            out.set(i, new StatBarsTooltip(bars));
            return out;
        }
        return lines;
    }

    private static Component label(String stat) {
        return Component.translatable("stat.orefishfarm." + stat);
    }

    private int labelWidth(Font font) {
        int w = 0;
        for (StatBars.Row r : this.bars.rows()) w = Math.max(w, font.width(label(r.stat())));
        return w + 4;
    }

    @Override
    public int getHeight(Font font) {
        return this.bars.rows().size() * ROW + 2;
    }

    @Override
    public int getWidth(Font font) {
        return labelWidth(font) + FishGenes.MAX_LEVEL * STEP + 3 + font.width("10/10");
    }

    @Override
    public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor g) {
        int lw = labelWidth(font);
        for (int i = 0; i < this.bars.rows().size(); i++) {
            StatBars.Row r = this.bars.rows().get(i);
            int ry = y + i * ROW;
            g.text(font, label(r.stat()), x, ry, LABEL, false);
            int color = 0xFF000000 | FishGenes.statColor(r.stat());
            for (int c = 0; c < FishGenes.MAX_LEVEL; c++) {
                int bx = x + lw + c * STEP, by = ry;
                int fill = c < r.level() ? color : EMPTY;
                if (c < r.potential()) {
                    g.fill(bx, by, bx + BOX_W, by + BOX_H, OUTLINE);
                    g.fill(bx + 1, by + 1, bx + BOX_W - 1, by + BOX_H - 1, fill);
                } else {
                    g.fill(bx, by, bx + BOX_W, by + BOX_H, fill);
                }
            }
            g.text(font, r.level() + "/" + r.potential(), x + lw + FishGenes.MAX_LEVEL * STEP + 3, ry, NUMBER, false);
        }
    }
}
