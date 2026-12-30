package IGoByJake.orefishfarm.client;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * Outer glass that can't be drawn in the wrong order ({@link GlassMode#ON_WATER}). The part of it with water right behind
 * goes onto the water itself: the same four corners, so the same place and the same distance, and a renderer keeps
 * those in the order they were given, water first. The rest of the glass is cut out round it and leans a hair, so that it
 * comes last with sorting switched off (as it is by default on Minecraft 1.20.6).
 */
public final class GlassOnWater {
    /** How far behind the glass its water may be (the tank's and the pipes' is one pixel). */
    private static final float NEAR = 1.6F / 16F, SLACK = 0.0001F;

    private GlassOnWater() {}

    /** A quad along an axis: flat = that axis, a and b the other two, and its corners along them. */
    private static final class Flat {
        final BakedQuad q;
        final int[] v;
        final int stride, flat, a, b, facing;
        final float plane;
        float a0 = Float.MAX_VALUE, a1 = -Float.MAX_VALUE, b0 = Float.MAX_VALUE, b1 = -Float.MAX_VALUE;

        Flat(BakedQuad q) {
            this.q = q;
            this.v = q.getVertices();
            this.stride = this.v.length / 4;
            Direction d = q.getDirection();
            this.facing = d.ordinal();
            this.flat = d.getAxis().ordinal();
            this.a = this.flat == 0 ? 1 : 0;
            this.b = this.flat == 2 ? 1 : 2;
            this.plane = at(0, this.flat) * d.getAxisDirection().getStep();
            for (int i = 0; i < 4; i++) {
                this.a0 = Math.min(this.a0, at(i, this.a));
                this.a1 = Math.max(this.a1, at(i, this.a));
                this.b0 = Math.min(this.b0, at(i, this.b));
                this.b1 = Math.max(this.b1, at(i, this.b));
            }
        }

        float at(int vertex, int what) {
            return Float.intBitsToFloat(this.v[vertex * this.stride + what]);
        }

        boolean behind(Flat glass) {
            return this.facing == glass.facing && glass.plane - this.plane > SLACK && glass.plane - this.plane < NEAR;
        }

        /** The texture's u (what = 4) or v (5) at a place on this quad. */
        float texture(int what, float x, float y) {
            float s = Math.min(1, Math.max(0, (x - this.a0) / (this.a1 - this.a0))), t = Math.min(1, Math.max(0, (y - this.b0) / (this.b1 - this.b0)));
            float o = 0, alongA = 0, alongB = 0;
            for (int i = 0; i < 4; i++) {
                boolean farA = at(i, this.a) > (this.a0 + this.a1) / 2, farB = at(i, this.b) > (this.b0 + this.b1) / 2;
                if (!farA && !farB) o = at(i, what);
                else if (farA && !farB) alongA = at(i, what);
                else if (!farA) alongB = at(i, what);
            }
            return o + s * (alongA - o) + t * (alongB - o);
        }
    }

    /** What to draw after this water, in this order, in place of this glass. */
    public static List<BakedQuad> glass(List<BakedQuad> glass, List<BakedQuad> water) {
        List<Flat> panes = glass.stream().map(Flat::new).toList(), waters = water.stream().map(Flat::new).toList();
        List<BakedQuad> out = new ArrayList<>();
        for (Flat w : waters) {
            float x = (w.a0 + w.a1) / 2, y = (w.b0 + w.b1) / 2;
            for (Flat g : panes) {
                if (!w.behind(g) || x < g.a0 || x > g.a1 || y < g.b0 || y > g.b1) continue;
                int[] v = w.v.clone();
                for (int i = 0; i < 4; i++) {
                    v[i * w.stride + 3] = g.v[3];
                    for (int uv = 4; uv < 6; uv++) v[i * w.stride + uv] = Float.floatToRawIntBits(g.texture(uv, w.at(i, w.a), w.at(i, w.b)));
                }
                out.add(new BakedQuad(v, -1, g.q.getDirection(), g.q.getSprite(), g.q.isShade(), g.q.getLightEmission()));
                break;
            }
        }
        for (Flat g : panes) {
            List<Flat> behind = waters.stream().filter(w -> w.behind(g) && w.a1 > g.a0 + SLACK && w.a0 < g.a1 - SLACK && w.b1 > g.b0 + SLACK && w.b0 < g.b1 - SLACK).toList();
            if (behind.isEmpty()) {
                out.add(GlassMode.lean(g.q));
                continue;
            }
            TreeSet<Float> as = new TreeSet<>(List.of(g.a0, g.a1)), bs = new TreeSet<>(List.of(g.b0, g.b1));
            for (Flat w : behind) {
                for (float x : new float[]{w.a0, w.a1}) if (x > g.a0 + SLACK && x < g.a1 - SLACK) as.add(x);
                for (float y : new float[]{w.b0, w.b1}) if (y > g.b0 + SLACK && y < g.b1 - SLACK) bs.add(y);
            }
            for (float x0 = as.first(); x0 < as.last(); x0 = as.higher(x0)) {
                for (float y0 = bs.first(); y0 < bs.last(); y0 = bs.higher(y0)) {
                    float x1 = as.higher(x0), y1 = bs.higher(y0), x = (x0 + x1) / 2, y = (y0 + y1) / 2;
                    if (behind.stream().anyMatch(w -> x > w.a0 && x < w.a1 && y > w.b0 && y < w.b1)) continue;
                    int[] v = g.v.clone();
                    for (int i = 0; i < 4; i++) {
                        float px = g.at(i, g.a) > (g.a0 + g.a1) / 2 ? x1 : x0, py = g.at(i, g.b) > (g.b0 + g.b1) / 2 ? y1 : y0;
                        v[i * g.stride + g.a] = Float.floatToRawIntBits(px);
                        v[i * g.stride + g.b] = Float.floatToRawIntBits(py);
                        for (int uv = 4; uv < 6; uv++) v[i * g.stride + uv] = Float.floatToRawIntBits(g.texture(uv, px, py));
                    }
                    out.add(GlassMode.lean(new BakedQuad(v, -1, g.q.getDirection(), g.q.getSprite(), g.q.isShade(), g.q.getLightEmission())));
                }
            }
        }
        return out;
    }
}
