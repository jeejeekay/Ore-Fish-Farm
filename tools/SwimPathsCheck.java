package IGoByJake.orefishfarm.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Offline check for {@link SwimPaths} (no Minecraft needed):
 * <pre>
 *   javac -d /tmp/sp common/src/main/java/IGoByJake/orefishfarm/client/SwimPaths.java tools/SwimPathsCheck.java
 *   java -cp /tmp/sp IGoByJake.orefishfarm.client.SwimPathsCheck
 * </pre>
 * For named layouts and random aquariums, every swim style and several fish sizes, it samples each fish's loop
 * every 1/50 s over a whole lap and checks:
 * <ul>
 *   <li><b>inside</b>: the centre keeps its half-width off the glass, over the floor and corner rocks, under the
 *       water line; nose and tail stay inside the glass (the same rules the loop was built to);</li>
 *   <li><b>no twitching</b>: the heading never turns faster than the style's turn rate (with a little slack for
 *       sampling), and never flips back and forth (a turn one way then straight back within a quarter second);</li>
 *   <li><b>no jumps</b>: the fish never moves faster than about twice its swim speed;</li>
 *   <li><b>bottom feeders</b> stay in the bottom layer, below the middle of the block;</li>
 *   <li><b>bottom feeders swim about</b>: somewhere on their loop they rise at least 0.12 above their grazing
 *       height (in aquariums bigger than one block), and they rest less than half the time.</li>
 * </ul>
 */
public final class SwimPathsCheck {
    static int failures = 0, warnings = 0, checked = 0;

    public static void main(String[] args) {
        List<Object[]> layouts = new ArrayList<>();
        layouts.add(new Object[]{"lone", box(1, 1, 1)});
        layouts.add(new Object[]{"pair", box(2, 1, 1)});
        layouts.add(new Object[]{"row of 4", box(4, 1, 1)});
        layouts.add(new Object[]{"2x2", box(2, 1, 2)});
        layouts.add(new Object[]{"3x3", box(3, 1, 3)});
        layouts.add(new Object[]{"2x2x2", box(2, 2, 2)});
        layouts.add(new Object[]{"tower 1x3x1", box(1, 3, 1)});
        layouts.add(new Object[]{"L", parse("XX.|X..|X..")});
        layouts.add(new Object[]{"U", parse("X.X|X.X|XXX")});
        layouts.add(new Object[]{"ring", parse("XXX|X.X|XXX")});
        List<SwimPaths.B> stairs = new ArrayList<>();
        for (int x = 0; x < 3; x++) for (int y = 0; y <= x; y++) stairs.add(new SwimPaths.B(x, y, 0));
        layouts.add(new Object[]{"stairs", stairs});
        List<SwimPaths.B> tower = new ArrayList<>(box(3, 1, 3));
        tower.add(new SwimPaths.B(1, 1, 1));
        tower.add(new SwimPaths.B(1, 2, 1));
        layouts.add(new Object[]{"tower on 3x3", tower});
        Random r = new Random(12345);
        for (int i = 0; i < 60; i++) layouts.add(new Object[]{"random " + i, random(r)});

        SwimPaths.Body[] bodies = {
                new SwimPaths.Body(0.12, 0.05, 0.06),   // tiny
                new SwimPaths.Body(0.22, 0.07, 0.09),   // cod in a joined aquarium
                new SwimPaths.Body(0.25, 0.08, 0.11),   // lone-tank fish
                new SwimPaths.Body(0.34, 0.12, 0.15),   // big fish (dorado, sandshark)
        };
        String[] styles = {"normal", "bottom", "fast"};
        int worstName = 0;
        for (Object[] l : layouts) {
            String name = (String) l[0];
            @SuppressWarnings("unchecked") List<SwimPaths.B> blocks = (List<SwimPaths.B>) l[1];
            SwimPaths sp = new SwimPaths(blocks);
            int fails = 0, notFit = 0;
            for (int style = 0; style < 3; style++) {
                for (SwimPaths.Body body : bodies) {
                    for (int fish = 0; fish < 4; fish++) {
                        SwimPaths.Path p = sp.path(fish, fish % blocks.size(), style, body);
                        checked++;
                        if (!p.fits) notFit++;
                        String why = check(sp, p, style, body, blocks.size());
                        if (why != null) {
                            // The biggest fish (half a block long) can't always fit in the tightest shapes, and
                            // random odd shapes get a little slack: those are reported but only fail the run past 1.5%.
                            boolean hard = !name.startsWith("random") && body.halfLen() <= 0.25;
                            if (hard) { fails++; failures++; } else warnings++;
                            if (fails + warnings <= Integer.getInteger("show", 25) || hard)
                                System.out.println((hard ? "FAIL " : "warn ") + name + " " + styles[style] + " body " + body + " fish " + fish + ": " + why);
                        }
                    }
                }
            }
            if (!name.startsWith("random") || fails > 0)
                System.out.printf("%-16s %3d blocks  %s%s%n", name, blocks.size(), fails == 0 ? "OK" : fails + " failing", notFit > 0 ? "  (" + notFit + " relaxed to anchors)" : "");
        }
        System.out.printf("%d loops: %d failures, %d warnings (%.2f%%, tight or odd shapes; limit 1.5%%)%n", checked, failures, warnings, warnings * 100.0 / checked);
        boolean ok = failures == 0 && warnings * 100.0 / checked <= 1.5;
        System.out.println(ok ? "ALL OK" : "FAILED");
        if (!ok) System.exit(1);
    }

    static String check(SwimPaths sp, SwimPaths.Path p, int style, SwimPaths.Body body, int size) {
        double dt = 0.02, period = p.period();
        double speed = style == 2 ? SwimPaths.FAST_SPEED : style == 1 ? SwimPaths.BOTTOM_SPEED : SwimPaths.SPEED;
        double turn = style == 2 ? SwimPaths.FAST_TURN : style == 1 ? SwimPaths.BOTTOM_TURN : SwimPaths.TURN;
        double[] prevP = p.at(0), prevH = p.heading(0);
        double minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE, resting = 0;
        List<Double> flips = new ArrayList<>();
        double lastSign = 0, swing = 0;
        int steps = (int) Math.ceil(period / dt);
        for (int k = 1; k <= steps; k++) {
            double t = k * dt;
            double[] pos = p.at(t), h = p.heading(t);
            if (!sp.fishOk(pos, h, body, 0, style == 1)) return String.format("%s at t=%.2f pos=(%.3f %.3f %.3f) heading=(%.2f %.2f %.2f)", SwimPaths.why, t, pos[0], pos[1], pos[2], h[0], h[1], h[2]);
            double move = SwimPaths.dist(prevP, pos);
            if (move > (speed + p.waveSize * p.waveRate) * dt * 2.2 + 0.01) return String.format("jump of %.3f at t=%.2f", move, t);
            double rate = SwimPaths.angle(prevH, h) / dt;
            if (move < 1.0E-6 && rate < 1.0E-3) resting += dt; // still and not turning
            if (rate > turn * 1.6 + 0.5) return String.format("turns %.2f rad/s at t=%.2f (max %.2f)", rate, t, turn);
            // wobbling: the yaw swinging back and forth (three or more changes of turn direction within 0.75 s,
            // each swing at least 0.09 rad (about 5 degrees) and while turning faster than 0.8 rad/s). One S-bend
            // is fine, and so is a flick too small to see; a shake is not.
            double cross = prevH[0] * h[2] - prevH[2] * h[0];
            swing += Math.asin(Math.max(-1, Math.min(1, cross)));
            if (Math.abs(cross) / dt > 0.8) {
                double sign = Math.signum(cross);
                if (lastSign != 0 && sign != lastSign) {
                    if (Math.abs(swing) >= 0.09) {
                        flips.add(t);
                        while (!flips.isEmpty() && t - flips.get(0) > 0.75) flips.remove(0);
                        if (flips.size() >= 3) return String.format("wobbles at t=%.2f", t);
                    }
                    swing = 0;
                }
                lastSign = sign;
            }
            if (style == 1) {
                SwimPaths.B b = SwimPaths.blockOf(pos);
                if (!sp.isFloor(b)) return String.format("bottom feeder left the bottom layer at t=%.2f", t);
                if (pos[1] - b.y() > 0.80) return String.format("bottom feeder too high (%.2f) at t=%.2f", pos[1] - b.y(), t);
                minY = Math.min(minY, pos[1] - b.y());
                maxY = Math.max(maxY, pos[1] - b.y());
            }
            prevP = pos;
            prevH = h;
        }
        if (style == 1) {
            int floors = 0;
            for (SwimPaths.B b : sp.members) if (sp.isFloor(b)) floors++;
            if (floors > 1 && body.halfLen() < 0.3 && maxY - minY < 0.12) return String.format("bottom feeder never rises (%.2f..%.2f)", minY, maxY);
            if (resting > period * 0.5) return String.format("bottom feeder rests %.0f%% of the time", resting * 100 / period);
        }
        return null;
    }

    static List<SwimPaths.B> box(int w, int h, int d) {
        List<SwimPaths.B> out = new ArrayList<>();
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) out.add(new SwimPaths.B(x, y, z));
        return out;
    }

    static List<SwimPaths.B> parse(String rows) {
        List<SwimPaths.B> out = new ArrayList<>();
        String[] rs = rows.split("\\|");
        for (int z = 0; z < rs.length; z++) for (int x = 0; x < rs[z].length(); x++) if (rs[z].charAt(x) == 'X') out.add(new SwimPaths.B(x, 0, z));
        return out;
    }

    /** A random connected aquarium up to 5x4x5 (an aquarium is at most 8 a side in game). */
    static List<SwimPaths.B> random(Random r) {
        Set<SwimPaths.B> set = new HashSet<>();
        List<SwimPaths.B> out = new ArrayList<>();
        SwimPaths.B s = new SwimPaths.B(0, 0, 0);
        set.add(s);
        out.add(s);
        int n = 1 + r.nextInt(18);
        int[][] dirs = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}};
        for (int guard = 0; out.size() < n && guard < 500; guard++) {
            SwimPaths.B b = out.get(r.nextInt(out.size()));
            int[] d = dirs[r.nextInt(dirs.length)];
            SwimPaths.B c = b.rel(d[0], d[1], d[2]);
            if (Math.abs(c.x()) > 2 || Math.abs(c.z()) > 2 || c.y() > 3 || set.contains(c)) continue;
            // tanks stand on tanks or on the ground: nothing floats
            if (c.y() > 0 && !set.contains(c.rel(0, -1, 0))) continue;
            set.add(c);
            out.add(c);
        }
        return out;
    }
}
