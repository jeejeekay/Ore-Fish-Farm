package IGoByJake.orefishfarm.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Where each fish swims in an aquarium (2.29.0). Pure Java with no Minecraft types, so it can be checked offline
 * ({@code tools/SwimPathsCheck.java}, run it before changing this).
 *
 * <p>Every fish follows its own closed loop of waypoints, worked out once per aquarium shape and fish body:
 * <ol>
 *   <li><b>Waypoints</b> by swim style: normal fish wander between blocks (through points on shared faces) with
 *       some runs along the glass; bottom feeders graze the floor lanes between the corner rocks and now and then
 *       lift off and wander about the lower water before settling again; fast swimmers lap the outside.</li>
 *   <li><b>Checked against the fish's body</b>: the loop is a centripetal Catmull-Rom spline (never overshoots or
 *       loops on itself). It is sampled densely; at every sample the fish's centre must keep its half-width off the
 *       glass and stay over the floor and under the water line, and its nose and tail (along the way it is heading
 *       there) must stay inside the glass. Wherever a sample fails, the waypoints either side are pulled toward
 *       safe anchors (block middles, face middles, lane middles) and the loop is checked again.</li>
 *   <li><b>Timed by distance and by turning</b>: each little piece of the loop takes as long as its length at the
 *       fish's speed or its turn at the fish's turn rate, whichever is longer. So a fish slows into a tight turn
 *       instead of whipping round.</li>
 * </ol>
 * A fish faces along the spline's own direction, which is smooth by construction. Nothing is clamped by which way
 * the fish faces, so there is no feedback between where it is pushed and where it looks (what made fish twitch in
 * corners before 2.29.0).
 */
public final class SwimPaths {
    public static final int NORMAL = 0, BOTTOM = 1, FAST = 2;

    /** Inner face of the glass, from the block edge. */
    static final double GLASS = 1 / 16.0;
    /** Floor surface in a bottom block, and the water line in a top block (13/16) less a little. */
    static final double FLOOR = 3 / 16.0, WATER = 0.80;
    /** Bottom feeders' usual height over their block's bottom. */
    public static final double BOTTOM_Y = 0.30;
    /** Rocks and plants sit in each floor block's corners: this far in from each side, up to {@link #ROCK_TOP}. */
    static final double ROCK_BAND = 0.34, ROCK_TOP = 0.66, ROCK_TOP_LOW = 0.45;
    /** Clearance kept between the glass and a fish's side, nose and tail. */
    static final double SIDE_GAP = 0.03, END_GAP = 0.02;
    /** Extra room the loop is fitted with, so it still fits between the points it was checked at. */
    static final double FIT_SLACK = 0.012;

    static final double SPEED = 0.35, BOTTOM_SPEED = 0.24, FAST_SPEED = 1.1; // blocks per second
    /** Most a fish turns per second (radians): normal, bottom feeder, fast swimmer. */
    static final double TURN = 1.7, BOTTOM_TURN = 2.0, FAST_TURN = 2.4;
    private static final int STOPS = 10, SAMPLES = 32, RELAX_ROUNDS = 40;

    public record B(int x, int y, int z) {
        B rel(int dx, int dy, int dz) { return new B(this.x + dx, this.y + dy, this.z + dz); }
    }

    /** The size of the fish this loop is for, in blocks: half its length, half its width, half its height. */
    public record Body(double halfLen, double halfWid, double halfHt) {
        /** Rounded, so similar fish share loops. */
        Body key() {
            return new Body(Math.round(this.halfLen * 50) / 50.0, Math.round(this.halfWid * 50) / 50.0, Math.round(this.halfHt * 50) / 50.0);
        }
    }

    // x-, x+, y-, y+, z-, z+
    private static final int[][] DIRS = {{-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};
    private static final int W = 0, E = 1, DOWN = 2, UP = 3, N = 4, S = 5;

    public final int hash;
    final List<B> members;
    final Set<B> set;
    final Map<B, Integer> glass = new HashMap<>();
    final boolean lone;
    private final Map<String, Path> paths = new java.util.concurrent.ConcurrentHashMap<>();
    private final Set<String> building = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** A flat grid over the aquarium's bounding box: -1 = not a tank block, else the block's glass mask (fast lookups). */
    private final int gx0, gy0, gz0, gw, gh, gd;
    private final byte[] grid;

    public SwimPaths(List<B> members) {
        this.members = new ArrayList<>(members);
        this.set = new HashSet<>(members);
        this.hash = members.hashCode();
        this.lone = members.size() <= 1;
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (B b : members) {
            x0 = Math.min(x0, b.x()); y0 = Math.min(y0, b.y()); z0 = Math.min(z0, b.z());
            x1 = Math.max(x1, b.x()); y1 = Math.max(y1, b.y()); z1 = Math.max(z1, b.z());
        }
        if (members.isEmpty()) { x0 = y0 = z0 = 0; x1 = y1 = z1 = 0; }
        this.gx0 = x0; this.gy0 = y0; this.gz0 = z0;
        this.gw = x1 - x0 + 1; this.gh = y1 - y0 + 1; this.gd = z1 - z0 + 1;
        this.grid = new byte[this.gw * this.gh * this.gd];
        java.util.Arrays.fill(this.grid, (byte) -1);
        for (B b : members) {
            int mask = 0;
            for (int d = 0; d < 6; d++) if (!this.set.contains(b.rel(DIRS[d][0], DIRS[d][1], DIRS[d][2]))) mask |= 1 << d;
            this.glass.put(b, mask);
            this.grid[cell(b.x(), b.y(), b.z())] = (byte) mask;
        }
    }

    private int cell(int x, int y, int z) {
        return ((y - this.gy0) * this.gd + (z - this.gz0)) * this.gw + (x - this.gx0);
    }

    /** The glass mask of the tank block at (x, y, z), or -1 if it isn't one. */
    int maskAt(int x, int y, int z) {
        if (x < this.gx0 || y < this.gy0 || z < this.gz0 || x >= this.gx0 + this.gw || y >= this.gy0 + this.gh || z >= this.gz0 + this.gd) return -1;
        return this.grid[cell(x, y, z)];
    }

    boolean isGlass(B b, int d) {
        int m = maskAt(b.x(), b.y(), b.z());
        return m < 0 || (m & (1 << d)) != 0;
    }

    boolean isFloor(B b) {
        int m = maskAt(b.x(), b.y(), b.z());
        return m >= 0 && (m & (1 << DOWN)) != 0;
    }

    /** The loop for fish number {@code fish} (whose tank block is member {@code home}) with this style and body. */
    public Path path(int fish, int home, int style, Body body) {
        Body k = body.key();
        return this.paths.computeIfAbsent(fish + "/" + home + "/" + style + "/" + k, s -> new Path(this, fish, home, style, k));
    }

    /** Builds loops off the render thread (a big aquarium's loops take a moment to fit). */
    private static final java.util.concurrent.ExecutorService WORKER = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Ore Fish Farm swim paths");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    /** As {@link #path}, but never waits: null until the loop has been built in the background. */
    public Path pathOrNull(int fish, int home, int style, Body body) {
        Body k = body.key();
        String key = fish + "/" + home + "/" + style + "/" + k;
        Path p = this.paths.get(key);
        if (p == null && this.building.add(key)) {
            WORKER.execute(() -> {
                try {
                    this.paths.put(key, new Path(this, fish, home, style, k));
                } catch (RuntimeException e) {
                    this.building.remove(key); // try again next frame rather than losing the fish
                }
            });
        }
        return p;
    }

    // ================================================================== rules

    static B blockOf(double[] p) {
        return new B((int) Math.floor(p[0]), (int) Math.floor(p[1]), (int) Math.floor(p[2]));
    }

    /** Whether a fish's centre may be at {@code p}: inside a tank block, its sides off the glass, over the floor and rocks, under the water line. */
    boolean centreOk(double[] p, Body body, double sideExtra, boolean bottom, double slack) {
        int bx = (int) Math.floor(p[0]), by = (int) Math.floor(p[1]), bz = (int) Math.floor(p[2]);
        int m = maskAt(bx, by, bz);
        if (m < 0) return no("centre outside the tank");
        double fx = p[0] - bx, fy = p[1] - by, fz = p[2] - bz;
        double side = GLASS + body.halfWid() + SIDE_GAP + sideExtra + slack;
        if ((m & 1 << W) != 0 && fx < side || (m & 1 << E) != 0 && fx > 1 - side || (m & 1 << N) != 0 && fz < side || (m & 1 << S) != 0 && fz > 1 - side)
            return no("side against the glass");
        // near an open side, the next block's glass edge (an inside corner) is just as close
        if (fz > 1 - side && cornerGlass(maskAt(bx, by, bz + 1), fx, side) || fz < side && cornerGlass(maskAt(bx, by, bz - 1), fx, side)
                || fx > 1 - side && cornerGlassZ(maskAt(bx + 1, by, bz), fz, side) || fx < side && cornerGlassZ(maskAt(bx - 1, by, bz), fz, side))
            return no("side against the glass");
        boolean floor = (m & 1 << DOWN) != 0;
        if (floor && fy < FLOOR + body.halfHt() + 0.02 + slack) return no("touching the floor");
        if ((m & 1 << UP) != 0 && fy > WATER - body.halfHt() - slack) return no("above the water line");
        double band = 0.5 * body.halfWid() + sideExtra + slack;
        if (floor && fy - body.halfHt() < (bottom ? ROCK_TOP : ROCK_TOP_LOW) + slack && inCorner(fx, band) && inCorner(fz, band))
            return no("in the corner rocks");
        return true;
    }

    private static boolean cornerGlass(int nm, double fx, double side) {
        return nm >= 0 && ((nm & 1 << W) != 0 && fx < side || (nm & 1 << E) != 0 && fx > 1 - side);
    }

    private static boolean cornerGlassZ(int nm, double fz, double side) {
        return nm >= 0 && ((nm & 1 << N) != 0 && fz < side || (nm & 1 << S) != 0 && fz > 1 - side);
    }

    /** Why the last check failed (for the offline checker). */
    static String why = "";

    private static boolean no(String reason) {
        why = reason;
        return false;
    }

    private static boolean inCorner(double f) {
        return inCorner(f, 0);
    }

    /** Within the rock band (widened by {@code extra}, the fish's half-width) from either side. */
    private static boolean inCorner(double f, double extra) {
        return f < ROCK_BAND + extra || f > 1 - ROCK_BAND - extra;
    }

    /** Whether a point of the fish's body (nose, tail) is inside the glass. */
    boolean bodyPointOk(double x, double y, double z, double slack) {
        int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
        int m = maskAt(bx, by, bz);
        if (m < 0) return no("nose or tail outside the tank");
        double fx = x - bx, fy = y - by, fz = z - bz, g = GLASS + END_GAP + slack;
        if ((m & 1 << W) != 0 && fx < g || (m & 1 << E) != 0 && fx > 1 - g || (m & 1 << N) != 0 && fz < g || (m & 1 << S) != 0 && fz > 1 - g)
            return no("nose or tail through the glass");
        if ((m & 1 << DOWN) != 0 && fy < FLOOR + 0.01 + slack) return no("nose or tail in the floor");
        if ((m & 1 << UP) != 0 && fy > WATER + 0.01 - slack) return no("nose or tail out of the water");
        return true;
    }

    /** The whole fish at {@code p} heading {@code h} (unit): centre, and points along it out to nose and tail. */
    boolean fishOk(double[] p, double[] h, Body body, double sideExtra, boolean bottom) {
        return fishOk(p, h, body, sideExtra, bottom, 0);
    }

    /** As above, with {@code slack} more room kept everywhere (the loop is fitted with some, so between samples it still fits). */
    boolean fishOk(double[] p, double[] h, Body body, double sideExtra, boolean bottom, double slack) {
        if (!centreOk(p, body, sideExtra, bottom, slack)) return false;
        for (int k = -2; k <= 2; k++) {
            if (k == 0) continue;
            double l = body.halfLen() * k * 0.5;
            if (!bodyPointOk(p[0] + h[0] * l, p[1] + h[1] * l, p[2] + h[2] * l, slack)) return false;
        }
        return true;
    }

    // ================================================================== a fish's loop

    public static final class Path {
        final int style;
        /** Waypoints, and where each may be pulled back to if the loop around it doesn't fit the fish. */
        double[][] pts;
        double[][] anchors;
        /** Seconds resting at each waypoint (bottom feeders grazing). */
        double[] dwell;
        /** Per segment: time at each of SAMPLES+1 sub-steps from the segment's start (after its dwell). */
        double[][] subTime;
        /** Per segment and sub-step: the way the fish faces, as yaw (as the renderer turns it: atan2(-z, x)) and pitch. */
        double[][] yaw, pitch;
        /** Seconds at the start of each segment spent turning in from the way the last one ended (0 almost always). */
        double[] lead;
        double[] start;
        double total;
        /** Bottom feeders weave a little side to side as they swim. */
        public final double wavePhase, waveRate, waveSize;
        /** Whether the loop fits the fish everywhere (false only if relaxing gave up; the renderer clamps then). */
        public final boolean fits;

        private final SwimPaths sp;
        private final Body body;

        Path(SwimPaths sp, int seed, int home, int style, Body body) {
            this.style = style;
            this.sp = sp;
            this.body = body;
            Random r = new Random(seed * 341873128712L + sp.hash + style * 7919L);
            List<double[]> pts = new ArrayList<>(), anchors = new ArrayList<>();
            List<Double> dwell = new ArrayList<>();
            if (style == FAST) Laps.build(sp, r, body, pts, anchors, dwell);
            else Wander.build(sp, r, home, style == BOTTOM, body, pts, anchors, dwell);
            this.wavePhase = r.nextDouble() * 6.2832;
            this.waveRate = 1.6 + r.nextDouble() * 1.4;
            this.waveSize = style == BOTTOM ? 0.02 + r.nextDouble() * 0.015 : 0;
            boolean ok = fit(sp, body, home, pts, anchors, dwell);
            // A loop that can't be made to fit gets a few fresh tries; a fast swimmer's lap that won't fit (odd
            // shapes) becomes a quick wander through the blocks instead.
            for (int attempt = 1; attempt <= 3 && !ok; attempt++) {
                Random r2 = new Random(seed * 341873128712L + sp.hash + style * 7919L + attempt * 104729L);
                pts.clear(); anchors.clear(); dwell.clear();
                if (style == FAST && attempt == 1) Laps.build(sp, r2, body, pts, anchors, dwell);
                else Wander.build(sp, r2, home, style == BOTTOM, body, pts, anchors, dwell);
                ok = fit(sp, body, home, pts, anchors, dwell);
            }
            this.fits = ok;
            buildTiming(style);
        }

        /** Takes these waypoints as the loop and fits it to the fish. True when every sample fits. */
        private boolean fit(SwimPaths sp, Body body, int home, List<double[]> pts, List<double[]> anchors, List<Double> dwell) {
            if (pts.size() < 3) { // a degenerate loop (a lone block with nowhere to go): a small circle round the middle
                pts.clear(); anchors.clear(); dwell.clear();
                B b = sp.members.get(Math.min(home, sp.members.size() - 1));
                double y = style == BOTTOM ? b.y() + BOTTOM_Y : b.y() + 0.5;
                for (int i = 0; i < 4; i++) {
                    double a = i * Math.PI / 2;
                    double[] c = {b.x() + 0.5 + Math.cos(a) * 0.08, y, b.z() + 0.5 + Math.sin(a) * 0.08};
                    pts.add(c); anchors.add(c.clone()); dwell.add(0.0);
                }
            }
            double[][] p = dedupe(pts, anchors, dwell);
            this.pts = p;
            this.anchors = anchors.toArray(new double[0][]);
            this.dwell = dwell.stream().mapToDouble(Double::doubleValue).toArray();
            // Fit the loop to the fish, then drop any point where it doubles straight back on itself (a reversal
            // on a line can't be turned smoothly), and fit again, until it settles.
            boolean ok = relax(sp, body);
            for (int round = 0; round < 6 && prune(); round++) ok = relax(sp, body);
            if (spread() < 0.15) { // squeezed into one spot (a big fish in a small tank): a small ring it can turn round
                ring(this.style == BOTTOM ? 0.06 : 0.09, this.style == BOTTOM ? Double.NaN : -1);
                ok = relax(sp, body);
            }
            if (ok && this.style == FAST) simplify(sp, body);
            return ok;
        }

        /** Fast swimmers: drops every waypoint the loop still fits without, so laps run in long smooth sweeps. */
        private void simplify(SwimPaths sp, Body body) {
            int pivots = 0;
            for (boolean b : this.pivot) if (b) pivots++;
            this.allowedPivots = pivots;
            for (boolean dropped = true; dropped && this.pts.length > 6; ) {
                dropped = false;
                for (int i = 0; i < this.pts.length && this.pts.length > 6; i++) {
                    double[][] p0 = this.pts, a0 = this.anchors;
                    double[] d0 = this.dwell;
                    int n = p0.length;
                    double[][] np = new double[n - 1][], na = new double[n - 1][];
                    double[] nd = new double[n - 1];
                    for (int j = 0, k = 0; j < n; j++) {
                        if (j == i) continue;
                        np[k] = p0[j]; na[k] = a0[j]; nd[k++] = d0[j];
                    }
                    this.pts = np; this.anchors = na; this.dwell = nd;
                    tangents();
                    if (fitsAll(sp, body)) { dropped = true; i--; }
                    else { this.pts = p0; this.anchors = a0; this.dwell = d0; }
                }
            }
            tangents();
        }

        private int allowedPivots;

        private boolean pivotFits(SwimPaths sp, Body body, int i) {
            int n = this.pts.length;
            double[] in = limited(tangent((i - 1 + n) % n, 1)), out = limited(tangent(i, 0));
            double ya = Math.atan2(-in[2], in[0]), yb = Math.atan2(-out[2], out[0]);
            double pa = Math.asin(Math.max(-1, Math.min(1, in[1]))), pb = Math.asin(Math.max(-1, Math.min(1, out[1])));
            for (int k = 0; k <= 8; k++) {
                double fr = k / 8.0;
                if (!sp.fishOk(this.pts[i], face(ya + wrap(yb - ya) * fr, pa + (pb - pa) * fr), body, this.waveSize, this.style == BOTTOM, FIT_SLACK)) return false;
            }
            return true;
        }

        /** Every sample and pivot of the loop fits (no changes made). */
        private boolean fitsAll(SwimPaths sp, Body body) {
            int n = this.pts.length, pivots = 0;
            for (boolean b : this.pivot) if (b) pivots++;
            if (pivots > this.allowedPivots) return false; // simplifying shouldn't add stop-and-turns
            for (int i = 0; i < n; i++) {
                if (this.pivot[i] && !pivotFits(sp, body, i)) return false;
                for (int k = 0; k <= SAMPLES; k += 2)
                    if (!fitsAt(sp, eval(i, (double) k / SAMPLES), tangent(i, (double) k / SAMPLES), body, this.waveSize)) return false;
            }
            return true;
        }

        private void buildTiming(int style) {
            int n = this.pts.length;
            // The way it faces along the loop: yaw from the horizontal direction of travel, held through steep
            // stretches (going straight up or down has no left or right, so it keeps the yaw it had); pitch from the
            // climb, limited (bottom feeders stay nearly level).
            double maxPitch = style == BOTTOM ? 0.25 : 0.5;
            this.yaw = new double[n][SAMPLES + 1];
            this.pitch = new double[n][SAMPLES + 1];
            double carry = Double.NaN;
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < n; i++) {
                    for (int k = 0; k <= SAMPLES; k++) {
                        double[] h = tangent(i, (double) k / SAMPLES);
                        double hz = Math.sqrt(h[0] * h[0] + h[2] * h[2]);
                        if (hz > 0.1) {
                            // follows the way it's going in proportion to how sideways that is: steep stretches
                            // fade into holding the yaw it had, with no switch to flick across
                            double y = Math.atan2(-h[2], h[0]);
                            if (Double.isNaN(carry)) carry = y;
                            else carry = carry + wrap(y - carry) * smooth((hz - 0.1) / 0.4);
                        } else if (Double.isNaN(carry)) continue;
                        this.yaw[i][k] = carry;
                        this.pitch[i][k] = Math.max(-maxPitch, Math.min(maxPitch, Math.atan2(h[1], hz)));
                    }
                }
                if (Double.isNaN(carry)) carry = 0; // never went sideways at all: face east
            }
            // at a pivot, face the way it will really go (the curve's first and last few samples bend while it
            // gets moving), so turning on the spot isn't followed by a little hitch
            for (int i = 0; i < n; i++) {
                if (!this.pivot[i]) continue;
                int pv = (i - 1 + n) % n;
                for (int k = 0; k < 3; k++) { this.yaw[i][k] = this.yaw[i][3]; this.pitch[i][k] = this.pitch[i][3]; }
                for (int k = SAMPLES - 2; k <= SAMPLES; k++) { this.yaw[pv][k] = this.yaw[pv][SAMPLES - 3]; this.pitch[pv][k] = this.pitch[pv][SAMPLES - 3]; }
            }
            smoothYaw();
            // timing: each sub-step takes as long as its length at swim speed or its turn at the turn rate
            double speed = style == FAST ? FAST_SPEED : style == BOTTOM ? BOTTOM_SPEED : SPEED;
            double turn = style == FAST ? FAST_TURN : style == BOTTOM ? BOTTOM_TURN : TURN;
            this.subTime = new double[n][SAMPLES + 1];
            this.start = new double[n + 1];
            this.lead = new double[n];
            for (int i = 0; i < n; i++) {
                double t = 0;
                double[] prevP = eval(i, 0);
                double[] prevF = face(this.yaw[i][0], this.pitch[i][0]);
                this.subTime[i][0] = 0;
                for (int k = 1; k <= SAMPLES; k++) {
                    double[] q = eval(i, (double) k / SAMPLES), fa = face(this.yaw[i][k], this.pitch[i][k]);
                    t += Math.max(dist(prevP, q) / speed, angle(prevF, fa) / turn);
                    this.subTime[i][k] = t;
                    prevP = q;
                    prevF = fa;
                }
                // the turn from the end of the last segment into this one (where yaw was carried) is timed here too
                double[] endPrev = face(this.yaw[(i - 1 + n) % n][SAMPLES], this.pitch[(i - 1 + n) % n][SAMPLES]);
                double lead = angle(endPrev, face(this.yaw[i][0], this.pitch[i][0])) / turn;
                if (lead > 1.0E-3) { // it turns on the spot first, then sets off
                    this.lead[i] = lead;
                    for (int k = 0; k <= SAMPLES; k++) this.subTime[i][k] += lead;
                }
                double min = style == FAST ? 0.05 : 0.4;
                double tt = this.subTime[i][SAMPLES];
                if (tt < min) for (int k = 1; k <= SAMPLES; k++) this.subTime[i][k] *= min / Math.max(1.0E-6, tt);
                this.start[i + 1] = this.start[i] + this.dwell[i] + this.subTime[i][SAMPLES];
            }
            this.total = this.start[n];
        }

        /** Evens out tiny back-and-forth flicks in the facing track, inside each segment (pivots stay sharp). */
        private void smoothYaw() {
            int n = this.pts.length, w = 3;
            for (int i = 0; i < n; i++) {
                double[] y = this.yaw[i].clone(), out = y.clone();
                for (int k = 1; k < SAMPLES; k++) {
                    double sum = 0, ws = 0;
                    for (int d = -w; d <= w; d++) {
                        int q = Math.max(0, Math.min(SAMPLES, k + d));
                        double wt = w + 1 - Math.abs(d);
                        sum += (y[k] + wrap(y[q] - y[k])) * wt;
                        ws += wt;
                    }
                    out[k] = sum / ws;
                }
                this.yaw[i] = out;
            }
        }

        static double smooth(double x) {
            x = Math.max(0, Math.min(1, x));
            return x * x * (3 - 2 * x);
        }

        static double wrap(double a) {
            while (a > Math.PI) a -= 2 * Math.PI;
            while (a < -Math.PI) a += 2 * Math.PI;
            return a;
        }

        /** Unit facing from yaw (renderer's: atan2(-z, x)) and pitch. */
        static double[] face(double yaw, double pitch) {
            double c = Math.cos(pitch);
            return new double[]{Math.cos(yaw) * c, Math.sin(pitch), -Math.sin(yaw) * c};
        }

        /** The widest sideways distance between any two waypoints. */
        private double spread() {
            double m = 0;
            for (double[] a : this.pts) for (double[] b : this.pts) m = Math.max(m, Math.hypot(a[0] - b[0], a[2] - b[2]));
            return m;
        }

        /** Replaces the loop with six points on a level ring round the waypoints' middle. */
        private void ring(double radius, double lowest) {
            double cx = 0, cy = 0, cz = 0, rest = 0, minY = Double.MAX_VALUE;
            for (int i = 0; i < this.pts.length; i++) {
                cx += this.pts[i][0]; cy += this.pts[i][1]; cz += this.pts[i][2];
                rest = Math.max(rest, this.dwell[i]);
                minY = Math.min(minY, this.pts[i][1]);
            }
            int n0 = this.pts.length;
            cx /= n0; cy /= n0; cz /= n0;
            if (Double.isNaN(lowest)) cy = minY; // bottom feeders keep to their grazing height
            this.pts = new double[6][];
            this.anchors = new double[6][];
            this.dwell = new double[6];
            for (int i = 0; i < 6; i++) {
                double a = i * Math.PI / 3;
                this.pts[i] = new double[]{cx + Math.cos(a) * radius, cy, cz + Math.sin(a) * radius};
                this.anchors[i] = new double[]{cx + Math.cos(a) * radius * 0.5, cy, cz + Math.sin(a) * radius * 0.5};
            }
            this.dwell[0] = rest;
        }

        /**
         * Removes waypoints where the loop turns back by more than about 140 degrees, or that sit on top of the next
         * one (keeping at least four). True if any went.
         */
        private boolean prune() {
            boolean any = false;
            for (int guard = 0; guard < 64 && this.pts.length > 4; guard++) {
                int n = this.pts.length, drop = -1;
                for (int i = 0; i < n && drop < 0; i++) if (dist(this.pts[i], this.pts[(i + 1) % n]) < 0.06) drop = i;
                if (drop < 0) break;
                int n2 = n - 1, j = (drop + 1) % n;
                this.dwell[j] = Math.max(this.dwell[j], this.dwell[drop]);
                double[][] np = new double[n2][], na = new double[n2][];
                double[] nd = new double[n2];
                for (int i = 0, k = 0; i < n; i++) {
                    if (i == drop) continue;
                    np[k] = this.pts[i];
                    na[k] = this.anchors[i];
                    nd[k++] = this.dwell[i];
                }
                this.pts = np;
                this.anchors = na;
                this.dwell = nd;
                any = true;
            }
            return any;
        }

        /** Drops waypoints that sit on top of the one before (they make the spline stall and spin). */
        private static double[][] dedupe(List<double[]> pts, List<double[]> anchors, List<Double> dwell) {
            for (int i = pts.size() - 1; i >= 0 && pts.size() > 3; i--) {
                int j = (i + 1) % pts.size();
                if (dist(pts.get(i), pts.get(j)) < 0.12) {
                    dwell.set(j == 0 ? 0 : j, Math.max(dwell.get(i), dwell.get(j)));
                    pts.remove(i);
                    anchors.remove(i);
                    dwell.remove(i);
                }
            }
            return pts.toArray(new double[0][]);
        }

        /**
         * The fish fits at p moving along h. On steep stretches it is drawn tilted at most {@link #maxPitch()} and
         * keeps whatever yaw it had, so there it must fit facing any way at that tilt.
         */
        private boolean fitsAt(SwimPaths sp, double[] p, double[] h, Body body, double extra) {
            double hz = Math.sqrt(h[0] * h[0] + h[2] * h[2]);
            if (hz > 0.25) return sp.fishOk(p, limited(h), body, extra, this.style == BOTTOM, FIT_SLACK);
            double pitch = Math.copySign(maxPitch(), h[1]);
            for (int k = 0; k < 8; k++)
                if (!sp.fishOk(p, face(k * Math.PI / 4, pitch), body, extra, this.style == BOTTOM, FIT_SLACK)) return false;
            return true;
        }

        double maxPitch() {
            return this.style == BOTTOM ? 0.25 : 0.5;
        }

        /** A direction with its climb limited the way the fish is drawn (steep stretches keep their direction). */
        double[] limited(double[] h) {
            double hz = Math.sqrt(h[0] * h[0] + h[2] * h[2]);
            if (hz <= 0.25) return h;
            double max = this.style == BOTTOM ? 0.25 : 0.5;
            double p = Math.max(-max, Math.min(max, Math.atan2(h[1], hz)));
            return face(Math.atan2(-h[2], h[0]), p);
        }

        /** Pulls waypoints toward their anchors wherever the loop doesn't fit the fish. True when it all fits. */
        private boolean relax(SwimPaths sp, Body body) {
            int n = this.pts.length;
            double extra = this.waveSize;
            // Only stretches next to a moved point can change, so only those are checked again each round.
            boolean[] dirty = new boolean[n], segBad = new boolean[n], pivBad = new boolean[n];
            java.util.Arrays.fill(dirty, true);
            for (int round = 0; round <= RELAX_ROUNDS; round++) {
                tangents();
                boolean any = false;
                for (int i = 0; i < n; i++) {
                    if (dirty[i]) {
                        pivBad[i] = this.pivot[i] && !pivotFits(sp, body, i);
                        segBad[i] = false;
                        for (int k = 0; k <= SAMPLES; k++) {
                            double f = (double) k / SAMPLES;
                            if (!fitsAt(sp, eval(i, f), tangent(i, f), body, extra)) { segBad[i] = true; break; }
                        }
                        dirty[i] = false;
                    }
                    any |= segBad[i] || pivBad[i];
                }
                if (!any) { tangents(); return true; }
                if (round == RELAX_ROUNDS) break; // the last round only checks
                double pull = round < RELAX_ROUNDS - 5 ? 0.35 : 1.0; // the last rounds go all the way to the anchors
                boolean[] move = new boolean[n];
                for (int i = 0; i < n; i++) {
                    if (segBad[i]) { move[i] = true; move[(i + 1) % n] = true; }
                    if (pivBad[i]) move[i] = true;
                }
                for (int i = 0; i < n; i++) {
                    if (!move[i]) continue;
                    for (int a = 0; a < 3; a++) this.pts[i][a] += (this.anchors[i][a] - this.pts[i][a]) * pull;
                }
                // two points pulled onto the same anchor would make the spline stall there: nudge the second a
                // little along the way to the next point
                for (int i = 0; i < n; i++) {
                    int j = (i + 1) % n;
                    if (dist(this.pts[i], this.pts[j]) >= 0.06) continue;
                    double[] q = this.pts[(j + 1) % n];
                    double d = Math.max(1.0E-6, dist(this.pts[j], q)), step = Math.min(0.08, d * 0.4);
                    for (int a = 0; a < 3; a++) this.pts[j][a] += (q[a] - this.pts[j][a]) / d * step;
                    move[j] = true;
                }
                // a moved point changes the tangents of it and its neighbours: segments i-2 .. i+1 need checking
                for (int i = 0; i < n; i++) if (move[i]) for (int d = -2; d <= 1; d++) dirty[Math.floorMod(i + d, n)] = true;
            }
            tangents();
            return false;
        }

        // ---------------------------------------------------------- spline

        /** Per waypoint: the tangent arriving and leaving (the same, except at a pivot), worked out by {@link #tangents}. */
        double[][] tan, tanOut;
        /** Per waypoint: whether the fish stops and turns on the spot there (the path turns too sharply to curve). */
        boolean[] pivot;
        /** Turns sharper than this (radians) are pivots. */
        static final double PIVOT_TURN = Math.toRadians(100);

        /**
         * Tangents for a cubic Hermite loop: at each waypoint the average of the directions in and out, as long as
         * the shorter of the two legs times how straight the turn is (so curves never overshoot much); zero at a
         * pivot, so the fish eases into the point and out of it.
         */
        void tangents() {
            int n = this.pts.length;
            this.tan = new double[n][3];
            this.tanOut = this.tan;
            this.pivot = new boolean[n];
            double[][] out = new double[n][];
            for (int i = 0; i < n; i++) {
                double[] a = this.pts[(i - 1 + n) % n], b = this.pts[i], c = this.pts[(i + 1) % n];
                double[] u = sub(b, a), v = sub(c, b);
                double lu = len(u), lv = len(v);
                if (lu < 1.0E-6 || lv < 1.0E-6) { this.pivot[i] = true; out[i] = this.tan[i]; continue; }
                double cos = dot(u, v) / (lu * lv);
                double turn = Math.acos(Math.max(-1, Math.min(1, cos)));
                if (turn > PIVOT_TURN) { this.pivot[i] = true; out[i] = this.tan[i]; continue; }
                double[] d = {u[0] / lu + v[0] / lv, u[1] / lu + v[1] / lv, u[2] / lu + v[2] / lv};
                double ld = len(d);
                if (ld < 1.0E-9) { this.pivot[i] = true; continue; }
                double mag = Math.min(lu, lv) * (0.5 + 0.5 * Math.cos(turn)) * 1.2;
                for (int k = 0; k < 3; k++) this.tan[i][k] = d[k] / ld * mag;
                out[i] = this.tan[i];
            }
            this.tanOut = out;
        }

        /** Cubic Hermite on segment i (point i to i+1) at f in 0..1. */
        double[] eval(int i, double f) {
            int n = this.pts.length;
            double[] p1 = this.pts[i], p2 = this.pts[(i + 1) % n], m1 = this.tanOut[i], m2 = this.tan[(i + 1) % n];
            double f2 = f * f, f3 = f2 * f;
            double h00 = 2 * f3 - 3 * f2 + 1, h10 = f3 - 2 * f2 + f, h01 = -2 * f3 + 3 * f2, h11 = f3 - f2;
            return new double[]{h00 * p1[0] + h10 * m1[0] + h01 * p2[0] + h11 * m2[0], h00 * p1[1] + h10 * m1[1] + h01 * p2[1] + h11 * m2[1],
                    h00 * p1[2] + h10 * m1[2] + h01 * p2[2] + h11 * m2[2]};
        }

        private double[] deriv(int i, double f) {
            int n = this.pts.length;
            double[] p1 = this.pts[i], p2 = this.pts[(i + 1) % n], m1 = this.tanOut[i], m2 = this.tan[(i + 1) % n];
            double f2 = f * f;
            double d00 = 6 * f2 - 6 * f, d10 = 3 * f2 - 4 * f + 1, d01 = -6 * f2 + 6 * f, d11 = 3 * f2 - 2 * f;
            return new double[]{d00 * p1[0] + d10 * m1[0] + d01 * p2[0] + d11 * m2[0], d00 * p1[1] + d10 * m1[1] + d01 * p2[1] + d11 * m2[1],
                    d00 * p1[2] + d10 * m1[2] + d01 * p2[2] + d11 * m2[2]};
        }

        /** The unit direction of travel on segment i at f (at a pivot end, the way it leaves or arrives). */
        double[] tangent(int i, double f) {
            double[] d = deriv(i, f);
            double l = len(d);
            if (l < 1.0E-7) { // easing out of or into a pivot: the direction just inside the segment
                d = deriv(i, f < 0.5 ? Math.min(1, f + 0.01) : Math.max(0, f - 0.01));
                l = len(d);
            }
            if (l < 1.0E-9) {
                int n = this.pts.length;
                d = sub(this.pts[(i + 1) % n], this.pts[i]);
                l = Math.max(1.0E-9, len(d));
            }
            return new double[]{d[0] / l, d[1] / l, d[2] / l};
        }

        static double[] sub(double[] a, double[] b) { return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
        static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
        static double len(double[] a) { return Math.sqrt(dot(a, a)); }

        // ---------------------------------------------------------- time

        /** Segment index and f at time t (seconds, any value: the loop repeats). f is 0 while resting at the waypoint. */
        private double[] seg(double t) {
            double u = t % this.total;
            if (u < 0) u += this.total;
            int n = this.pts.length;
            int lo = 0, hi = n - 1;
            while (lo < hi) { // last segment whose start <= u
                int mid = (lo + hi + 1) >>> 1;
                if (this.start[mid] <= u) lo = mid; else hi = mid - 1;
            }
            int i = lo;
            double into = u - this.start[i] - this.dwell[i];
            if (into <= this.lead[i]) return new double[]{i, 0, Math.max(0, into)};
            double[] st = this.subTime[i];
            int k = 0;
            while (k < SAMPLES - 1 && st[k + 1] < into) k++;
            double span = st[k + 1] - st[k];
            double f = (k + (span <= 0 ? 1 : Math.max(0, Math.min(1, (into - st[k]) / span)))) / SAMPLES;
            return new double[]{i, f, into};
        }

        /** Where the fish's centre is at time t. */
        public double[] at(double t) {
            double[] s = seg(t);
            int i = (int) s[0];
            double[] p = eval(i, s[1]);
            if (this.waveSize > 0 && s[1] > 0) { // a sine across the way it faces, fading in and out over 0.8 s at each stop
                double yaw = yawAt(i, s[1]);
                double moving = Math.max(0, s[2] - this.lead[i]), left = this.subTime[i][SAMPLES] - s[2];
                double fade = smooth(Math.min(moving, left) / 0.8);
                double w = Math.sin(t * this.waveRate + this.wavePhase) * this.waveSize * fade;
                p = new double[]{p[0] + Math.sin(yaw) * w, p[1], p[2] + Math.cos(yaw) * w};
            }
            // height kept between the floor and the water line (only up and down: never sideways, so it can't
            // fight the way the fish faces); the loop is fitted so this almost never bites
            B b = blockOf(p);
            if (this.sp.set.contains(b)) {
                double lo = b.y() + (this.sp.isGlass(b, DOWN) ? FLOOR + this.body.halfHt() + 0.021 : 0);
                double hi = b.y() + (this.sp.isGlass(b, UP) ? WATER - this.body.halfHt() - 0.001 : 1);
                if (hi >= lo) p[1] = Math.max(lo, Math.min(hi, p[1]));
            }
            return p;
        }

        private double yawAt(int i, double f) {
            double x = f * SAMPLES;
            int k = Math.min(SAMPLES - 1, (int) Math.floor(x));
            return this.yaw[i][k] + wrap(this.yaw[i][k + 1] - this.yaw[i][k]) * (x - k);
        }

        /** Which way the fish faces at time t (unit): along its path (yaw held through steep stretches); resting, the way it arrived. */
        public double[] heading(double t) {
            double[] s = seg(t);
            int i = (int) s[0];
            if (this.lead[i] > 0 && s[1] == 0) { // turning on the spot into this segment (resting: still the old way)
                int n = this.pts.length, pv = (i - 1 + n) % n;
                double frac = Math.max(0, Math.min(1, s[2] / this.lead[i]));
                double ya = this.yaw[pv][SAMPLES], yb = this.yaw[i][0];
                return face(ya + wrap(yb - ya) * frac, this.pitch[pv][SAMPLES] + (this.pitch[i][0] - this.pitch[pv][SAMPLES]) * frac);
            }
            double x = s[1] * SAMPLES;
            int k = Math.min(SAMPLES - 1, (int) Math.floor(x));
            double f = x - k;
            double y0 = this.yaw[i][k], y1 = this.yaw[i][k + 1];
            double yaw = y0 + wrap(y1 - y0) * f, pitch = this.pitch[i][k] + (this.pitch[i][k + 1] - this.pitch[i][k]) * f;
            return face(yaw, pitch);
        }

        /** The block the fish is in at time t (for lighting and a last-resort clamp). */
        public B blockAt(double t) {
            return blockOf(at(t));
        }

        public double period() {
            return this.total;
        }
    }

    // ================================================================== normal fish and bottom feeders

    private static final class Wander {
        static void build(SwimPaths sp, Random r, int home, boolean bottom, Body body, List<double[]> pts, List<double[]> anchors, List<Double> dwell) {
            double laneOff = bottom ? (r.nextDouble() * 2 - 1) * 0.03 : 0;
            B first = sp.members.get(Math.min(home, sp.members.size() - 1));
            if (bottom && !sp.isFloor(first)) {
                B f = first;
                while (sp.set.contains(f.rel(0, -1, 0)) && !sp.isFloor(f)) f = f.rel(0, -1, 0);
                if (sp.isFloor(f)) first = f;
                else for (B b : sp.members) if (sp.isFloor(b)) { first = b; break; }
            }
            int floors = 0, lifts = 0;
            for (B m : sp.members) if (sp.isFloor(m)) floors++;
            B cur = first;
            for (int i = 0; i <= STOPS; i++) {
                B next = cur;
                if (i == STOPS && bottom && lifts == 0 && floors > 1) { // every bottom feeder lifts off at least once
                    excursion(sp, r, cur, body, pts, anchors, dwell);
                    lifts++;
                }
                if (i == STOPS) next = first;
                else if (i > 0) {
                    List<B> near = new ArrayList<>();
                    near.add(cur);
                    for (int d = 0; d < 6; d++) {
                        if (sp.isGlass(cur, d)) continue;
                        B nb = cur.rel(DIRS[d][0], DIRS[d][1], DIRS[d][2]);
                        if (!bottom || (d != UP && d != DOWN && sp.isFloor(nb))) near.add(nb);
                    }
                    next = near.get(r.nextInt(near.size()));
                }
                if (!next.equals(cur) && !walk(sp, r, cur, next, bottom, laneOff, body, pts, anchors, dwell)) next = cur;
                cur = next;
                if (i == STOPS) break;
                if (bottom) {
                    grazeStop(sp, r, cur, laneOff, body, pts, anchors, dwell);
                    // now and then it lifts off the floor and wanders about the lower water before settling again
                    if (r.nextFloat() < 0.35F) {
                        excursion(sp, r, cur, body, pts, anchors, dwell);
                        lifts++;
                    }
                } else {
                    stop(sp, r, cur, body, pts, anchors, dwell);
                }
            }
        }

        /** A normal fish's stop in block b: a point clear of the glass, or now and then a run along one glass wall. */
        static void stop(SwimPaths sp, Random r, B b, Body body, List<double[]> pts, List<double[]> anchors, List<Double> dwell) {
            double[] mid = middle(sp, b, body);
            List<Integer> walls = new ArrayList<>();
            for (int d : new int[]{W, E, N, S}) if (sp.isGlass(b, d)) walls.add(d);
            if (walls.isEmpty() || r.nextFloat() >= 0.35F) {
                add(pts, anchors, dwell, inside(sp, r, b, body), mid, 0);
                return;
            }
            int d = walls.get(r.nextInt(walls.size()));
            double off = GLASS + body.halfWid() + SIDE_GAP + 0.04;
            double a0 = Math.min(0.5, 0.15 + body.halfLen()), a1 = 1 - a0;
            double s0 = a0 + r.nextDouble() * (a1 - a0), s1 = r.nextBoolean() ? a0 : a1;
            double y = inside(sp, r, b, body)[1];
            for (double along : new double[]{s0, s1}) {
                double across = (d == E || d == S) ? 1 - off : off;
                double[] p = (d == W || d == E) ? new double[]{b.x() + across, y, b.z() + along} : new double[]{b.x() + along, y, b.z() + across};
                add(pts, anchors, dwell, p, mid, 0);
            }
        }

        /** A bottom feeder's stop: low over the floor on the clear lanes (a plus through the block's middle), sometimes a rest. */
        static void grazeStop(SwimPaths sp, Random r, B b, double laneOff, Body body, List<double[]> pts, List<double[]> anchors, List<Double> dwell) {
            double y = b.y() + Math.max(BOTTOM_Y, FLOOR + body.halfHt() + 0.045);
            double reach = Math.max(0, 0.5 - GLASS - END_GAP - body.halfLen() - 0.03); // it faces along the lane
            boolean alongX = r.nextBoolean();
            double along = (r.nextDouble() * 2 - 1) * Math.min(0.3, reach);
            double x = b.x() + 0.5 + (alongX ? along : laneOff), z = b.z() + 0.5 + (alongX ? laneOff : along);
            double rest = r.nextFloat() < 0.15F ? 0.6 + r.nextDouble() * 1.2 : 0;
            // through the block's middle first, so it only ever swims along the clear lanes (a plus between the rocks)
            double[] mid = {b.x() + 0.5 + laneOff, y, b.z() + 0.5 + laneOff};
            if (pts.isEmpty() || dist(pts.get(pts.size() - 1), mid) > 0.1) add(pts, anchors, dwell, mid, new double[]{b.x() + 0.5, y, b.z() + 0.5}, 0);
            add(pts, anchors, dwell, new double[]{x, y, z}, new double[]{b.x() + 0.5 + (alongX ? along * 0.5 : laneOff), y, b.z() + 0.5 + (alongX ? laneOff : along * 0.5)}, rest);
            add(pts, anchors, dwell, mid.clone(), new double[]{b.x() + 0.5, y, b.z() + 0.5}, 0);
        }

        /**
         * Lifts off the floor and swims about the lower water for a while: out along a lane while climbing, back to the
         * block's middle, maybe on into a floor neighbour (through the shared face at the same height), then down again
         * along a lane. It only ever crosses a block along its lanes, so it never passes over the corner rocks low down.
         */
        static void excursion(SwimPaths sp, Random r, B b, Body body, List<double[]> pts, List<double[]> anchors, List<Double> dwell) {
            double graze = Math.max(BOTTOM_Y, FLOOR + body.halfHt() + 0.045);
            double arm = Math.max(0.1, 0.5 - GLASS - END_GAP - body.halfLen() - 0.03);
            B at = b;
            double y = graze;
            for (int k = 0, n = 2 + r.nextInt(2); k < n; k++) {
                double hi = sp.isGlass(at, UP) ? Math.min(0.7, WATER - body.halfHt() - 0.03) : 0.75;
                double want = Math.min(hi, graze + 0.15 + r.nextDouble() * 0.3);
                double o = (0.6 + r.nextDouble() * 0.4) * arm * (r.nextBoolean() ? 1 : -1);
                double rise = Math.min(want - y, Math.abs(o) / 1.2); // climb gently while it moves
                double ny = y + Math.max(0, rise);
                boolean ax = r.nextBoolean();
                double[] p = {at.x() + 0.5 + (ax ? o : 0), at.y() + ny, at.z() + 0.5 + (ax ? 0 : o)};
                add(pts, anchors, dwell, p, new double[]{at.x() + 0.5 + (ax ? o * 0.5 : 0), p[1], at.z() + 0.5 + (ax ? 0 : o * 0.5)}, 0);
                double[] mid = {at.x() + 0.5, at.y() + ny, at.z() + 0.5};
                add(pts, anchors, dwell, mid, mid.clone(), 0);
                y = ny;
                // sometimes on through a face into a floor neighbour, at this height
                List<Integer> ways = new ArrayList<>();
                for (int d : new int[]{W, E, N, S}) if (!sp.isGlass(at, d) && sp.isFloor(at.rel(DIRS[d][0], 0, DIRS[d][2]))) ways.add(d);
                if (!ways.isEmpty() && r.nextBoolean()) {
                    int d = ways.get(r.nextInt(ways.size()));
                    B to = at.rel(DIRS[d][0], 0, DIRS[d][2]);
                    double[] f = {(at.x() + to.x()) / 2.0 + 0.5, at.y() + y, (at.z() + to.z()) / 2.0 + 0.5};
                    add(pts, anchors, dwell, f, f.clone(), 0);
                    double[] m2 = {to.x() + 0.5, to.y() + y, to.z() + 0.5};
                    add(pts, anchors, dwell, m2, m2.clone(), 0);
                    at = to;
                }
            }
            // back down along a lane, then home through the bottom layer
            double o = (0.6 + r.nextDouble() * 0.4) * arm * (r.nextBoolean() ? 1 : -1);
            boolean ax = r.nextBoolean();
            double fall = Math.min(y - graze, Math.abs(o) / 1.2);
            double[] down = {at.x() + 0.5 + (ax ? o : 0), at.y() + y - fall, at.z() + 0.5 + (ax ? 0 : o)};
            add(pts, anchors, dwell, down, new double[]{at.x() + 0.5, down[1], at.z() + 0.5}, 0);
            if (y - fall > graze + 0.01) {
                double[] mid = {at.x() + 0.5, at.y() + graze, at.z() + 0.5};
                add(pts, anchors, dwell, mid, mid.clone(), 0);
            }
            if (!at.equals(b)) walk(sp, r, at, b, true, 0, body, pts, anchors, dwell);
        }

        /** Face points along a shortest route from a to b (bottom feeders: only sideways through the bottom layer). */
        static boolean walk(SwimPaths sp, Random r, B a, B b, boolean bottom, double laneOff, Body body, List<double[]> pts, List<double[]> anchors, List<Double> dwell) {
            Map<B, B> prev = new HashMap<>();
            ArrayDeque<B> q = new ArrayDeque<>();
            prev.put(a, a);
            q.add(a);
            while (!q.isEmpty() && !prev.containsKey(b)) {
                B c = q.poll();
                for (int d = 0; d < 6; d++) {
                    if (sp.isGlass(c, d)) continue;
                    if (bottom && (d == UP || d == DOWN)) continue;
                    B nb = c.rel(DIRS[d][0], DIRS[d][1], DIRS[d][2]);
                    if (bottom && !sp.isFloor(nb)) continue;
                    if (prev.putIfAbsent(nb, c) == null) q.add(nb);
                }
            }
            if (!prev.containsKey(b)) return false;
            List<B> route = new ArrayList<>();
            for (B c = b; !c.equals(a); c = prev.get(c)) route.add(0, c);
            B from = a;
            int[] lastDir = null;
            if (bottom && !pts.isEmpty()) { // bottom feeders leave a block from its middle (it may have come in another way)
                double y = a.y() + Math.max(BOTTOM_Y, FLOOR + body.halfHt() + 0.045);
                double[] last = pts.get(pts.size() - 1), m = {a.x() + 0.5 + laneOff * 0.5, y, a.z() + 0.5 + laneOff * 0.5};
                if (Math.hypot(last[0] - m[0], last[2] - m[2]) > 0.12 || Math.abs(last[1] - y) > 0.05)
                    add(pts, anchors, dwell, m, new double[]{a.x() + 0.5, y, a.z() + 0.5}, 0);
            }
            for (B to : route) {
                int[] dir = {to.x() - from.x(), to.y() - from.y(), to.z() - from.z()};
                if (lastDir != null && (dir[0] != lastDir[0] || dir[1] != lastDir[1] || dir[2] != lastDir[2])) {
                    // the route turns inside this block: pass through its clear middle, not across its corner (rocks)
                    double y = bottom ? from.y() + Math.max(BOTTOM_Y, FLOOR + body.halfHt() + 0.045) : safeY(sp, from, body, from.y() + 0.5);
                    double[] m = {from.x() + 0.5 + (bottom ? laneOff * 0.5 : 0), y, from.z() + 0.5 + (bottom ? laneOff * 0.5 : 0)};
                    add(pts, anchors, dwell, m, new double[]{from.x() + 0.5, y, from.z() + 0.5}, 0);
                }
                lastDir = dir;
                double cx = (from.x() + to.x()) / 2.0 + 0.5, cy = (from.y() + to.y()) / 2.0 + 0.5, cz = (from.z() + to.z()) / 2.0 + 0.5;
                double[] p, anchor;
                if (bottom) {
                    double y = from.y() + Math.max(BOTTOM_Y, FLOOR + body.halfHt() + 0.045);
                    boolean alongX = from.x() != to.x();
                    double side = laneOff + (r.nextDouble() * 2 - 1) * 0.02;
                    p = new double[]{cx + (alongX ? 0 : side), y, cz + (alongX ? side : 0)};
                    anchor = new double[]{cx, y, cz};
                } else {
                    double j = 0.25;
                    p = new double[]{cx, cy, cz};
                    if (from.x() == to.x()) p[0] += (r.nextDouble() * 2 - 1) * j;
                    if (from.y() == to.y()) p[1] += (r.nextDouble() * 2 - 1) * j * 0.5;
                    if (from.z() == to.z()) p[2] += (r.nextDouble() * 2 - 1) * j;
                    anchor = new double[]{cx, cy, cz};
                    if (from.y() == to.y()) anchor[1] = safeY(sp, from, body, cy);
                }
                add(pts, anchors, dwell, p, anchor, 0);
                from = to;
            }
            return true;
        }

        /** A random point in block b clear of its glass, the floor's rocks and the water line. */
        static double[] inside(SwimPaths sp, Random r, B b, Body body) {
            double in = Math.min(0.45, GLASS + body.halfWid() + SIDE_GAP + 0.08);
            double lo = sp.isGlass(b, DOWN) ? FLOOR + body.halfHt() + 0.1 : 0.05;
            double hi = sp.isGlass(b, UP) ? WATER - body.halfHt() - 0.04 : 0.95;
            if (hi < lo) hi = lo = (lo + hi) / 2;
            double x = in + r.nextDouble() * (1 - 2 * in), z = in + r.nextDouble() * (1 - 2 * in), y = lo + r.nextDouble() * (hi - lo);
            if (sp.isGlass(b, DOWN) && y - body.halfHt() < ROCK_TOP_LOW && inCorner(x, body.halfWid()) && inCorner(z, body.halfWid())) y = Math.min(hi, ROCK_TOP_LOW + body.halfHt() + 0.02);
            return new double[]{b.x() + x, b.y() + y, b.z() + z};
        }

        static double[] middle(SwimPaths sp, B b, Body body) {
            return new double[]{b.x() + 0.5, safeY(sp, b, body, b.y() + 0.5), b.z() + 0.5};
        }

        static double safeY(SwimPaths sp, B b, Body body, double y) {
            double lo = b.y() + (sp.isGlass(b, DOWN) ? FLOOR + body.halfHt() + 0.05 : 0.05);
            double hi = b.y() + (sp.isGlass(b, UP) ? WATER - body.halfHt() - 0.03 : 0.95);
            return hi < lo ? (lo + hi) / 2 : Math.max(lo, Math.min(hi, y));
        }
    }

    // ================================================================== fast swimmers

    private static final class Laps {
        static void build(SwimPaths sp, Random r, Body body, List<double[]> pts, List<double[]> anchors, List<Double> dwell) {
            Map<Long, int[]> cols = new HashMap<>();
            int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE, y0 = Integer.MAX_VALUE, y1 = Integer.MIN_VALUE;
            for (B b : sp.members) {
                cols.merge(col(b.x(), b.z()), new int[]{b.y(), b.y()}, (o, nn) -> new int[]{Math.min(o[0], nn[0]), Math.max(o[1], nn[1])});
                x0 = Math.min(x0, b.x()); x1 = Math.max(x1, b.x());
                z0 = Math.min(z0, b.z()); z1 = Math.max(z1, b.z());
                y0 = Math.min(y0, b.y()); y1 = Math.max(y1, b.y());
            }
            double near = GLASS + body.halfWid() + SIDE_GAP + 0.05;
            double in = near + r.nextDouble() * 0.16;
            double band = 0.55 + r.nextDouble() * 0.45, bandLo = r.nextDouble() * (1 - band), bandHi = bandLo + band;
            // laps go round the corners, so in the bottom layer they keep above the rocks there
            double lo = y0 + Math.max(FLOOR + body.halfHt() + 0.12, ROCK_TOP_LOW + body.halfHt() + 0.03), hi = Math.max(lo, y1 + WATER - body.halfHt() - 0.06);
            if (sp.members.size() == (x1 - x0 + 1) * (z1 - z0 + 1) * (y1 - y0 + 1)) {
                rect(sp, r, in, lo, hi, bandLo, bandHi, x0, z0, x1, z1, pts, anchors, dwell);
                return;
            }
            List<int[]> ring = outline(cols, r);
            if (ring.size() < 2) {
                rect(sp, r, in, lo, hi, bandLo, bandHi, x0, z0, x1, z1, pts, anchors, dwell);
                return;
            }
            List<int[]> seq = new ArrayList<>();
            List<Boolean> wall = new ArrayList<>();
            for (int lap = 0; lap < 2; lap++) {
                for (int[] c : ring) { seq.add(c); wall.add(true); }
                if (r.nextFloat() < 0.6F) for (int[] c : wander(cols, ring.get(ring.size() - 1), ring.get(0), r)) { seq.add(c); wall.add(false); }
            }
            int n = seq.size(), onWall = 0, idx = 0;
            for (boolean w : wall) if (w) onWall++;
            for (int i = 0; i < n; i++) {
                int[] c = seq.get(i), a = seq.get((i - 1 + n) % n), b = seq.get((i + 1) % n);
                int dx = Integer.signum(b[0] - a[0]), dz = Integer.signum(b[1] - a[1]);
                columnPoint(sp, cols, c[0], c[1], wall.get(i) ? in : 0.5, dx, dz, body, bandLo, bandHi, (double) idx / Math.max(1, onWall), pts, anchors, dwell);
                if (wall.get(i)) idx++;
            }
        }

        static long col(int x, int z) { return ((long) x << 32) ^ (z & 0xffffffffL); }

        private static final int[][] STEPS = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};

        static double bandY(double lo, double hi, double bandLo, double bandHi, double frac) {
            double a = lo + (hi - lo) * bandLo, b = lo + (hi - lo) * bandHi;
            return a + (b - a) * (0.5 - 0.5 * Math.cos(2 * Math.PI * frac));
        }

        static void rect(SwimPaths sp, Random r, double in, double lo, double hi, double bandLo, double bandHi, int x0, int z0, int x1, int z1,
                         List<double[]> pts, List<double[]> anchors, List<Double> dwell) {
            double ax = x0 + in, bx = x1 + 1 - in, az = z0 + in, bz = z1 + 1 - in;
            double rad = Math.min(0.35, Math.min(bx - ax, bz - az) / 2);
            double mx = (x0 + x1 + 1) / 2.0, mz = (z0 + z1 + 1) / 2.0;
            List<double[]> ring = new ArrayList<>();
            double[][] corners = {{bx, bz, 0}, {ax, bz, 1}, {ax, az, 2}, {bx, az, 3}};
            for (double[] c : corners) {
                double cx = c[0] + (c[0] == bx ? -rad : rad), cz = c[1] + (c[1] == bz ? -rad : rad);
                for (int k = 0; k < 3; k++) {
                    double a = c[2] * Math.PI / 2 + k * Math.PI / 4;
                    ring.add(new double[]{cx + Math.cos(a) * rad, cz + Math.sin(a) * rad});
                }
            }
            if (r.nextBoolean()) Collections.reverse(ring);
            int shift = r.nextInt(ring.size()), laps = 3 + r.nextInt(3), n = ring.size() * laps;
            for (int i = 0; i < n; i++) {
                double[] q = ring.get((i + shift) % ring.size());
                double y = bandY(lo, hi, bandLo, bandHi, (double) i / n);
                // anchor: partway toward the middle, so a lap that doesn't fit shrinks inward
                add(pts, anchors, dwell, new double[]{q[0], y, q[1]}, new double[]{q[0] + (mx - q[0]) * 0.4, y, q[1] + (mz - q[1]) * 0.4}, 0);
            }
            if (r.nextFloat() < 0.6F) for (int k = 0, m = 2 + r.nextInt(2); k < m; k++) {
                double[] v = {ax + r.nextDouble() * (bx - ax), lo + r.nextDouble() * (hi - lo), az + r.nextDouble() * (bz - az)};
                add(pts, anchors, dwell, v, new double[]{mx, v[1], mz}, 0);
            }
        }

        static List<int[]> outline(Map<Long, int[]> cols, Random r) {
            List<int[]> edge = new ArrayList<>();
            for (long k : cols.keySet()) {
                int x = (int) (k >> 32), z = (int) k;
                if (isEdge(cols, x, z)) edge.add(new int[]{x, z});
            }
            if (edge.isEmpty()) return edge;
            edge.sort((u, v) -> u[0] != v[0] ? Integer.compare(u[0], v[0]) : Integer.compare(u[1], v[1]));
            int[] st = edge.get(0);
            boolean right = r.nextBoolean();
            int dir = 1, x = st[0], z = st[1];
            List<int[]> out = new ArrayList<>();
            for (int guard = 0; guard < cols.size() * 4 + 8; guard++) {
                out.add(new int[]{x, z});
                int[] order = right ? new int[]{(dir + 3) % 4, dir, (dir + 1) % 4, (dir + 2) % 4} : new int[]{(dir + 1) % 4, dir, (dir + 3) % 4, (dir + 2) % 4};
                boolean moved = false;
                for (int nd : order) {
                    int nx = x + STEPS[nd][0], nz = z + STEPS[nd][1];
                    if (!cols.containsKey(col(nx, nz)) || !isEdge(cols, nx, nz)) continue;
                    x = nx; z = nz; dir = nd; moved = true;
                    break;
                }
                if (!moved || (x == st[0] && z == st[1])) break;
            }
            return out;
        }

        static boolean isEdge(Map<Long, int[]> cols, int x, int z) {
            for (int[] d : STEPS) if (!cols.containsKey(col(x + d[0], z + d[1]))) return true;
            return false;
        }

        static List<int[]> wander(Map<Long, int[]> cols, int[] from, int[] to, Random r) {
            List<int[]> out = new ArrayList<>();
            int x = from[0], z = from[1];
            for (int i = 0, n = 2 + r.nextInt(4); i < n; i++) {
                List<int[]> opts = new ArrayList<>();
                for (int[] d : STEPS) if (cols.containsKey(col(x + d[0], z + d[1]))) opts.add(new int[]{x + d[0], z + d[1]});
                if (opts.isEmpty()) break;
                int[] c = opts.get(r.nextInt(opts.size()));
                x = c[0]; z = c[1];
                out.add(c);
            }
            Map<Long, Long> prev = new HashMap<>();
            ArrayDeque<int[]> q = new ArrayDeque<>();
            q.add(new int[]{x, z});
            prev.put(col(x, z), Long.MIN_VALUE);
            long goal = col(to[0], to[1]);
            while (!q.isEmpty() && !prev.containsKey(goal)) {
                int[] c = q.poll();
                for (int[] d : STEPS) {
                    long k = col(c[0] + d[0], c[1] + d[1]);
                    if (!cols.containsKey(k) || prev.containsKey(k)) continue;
                    prev.put(k, col(c[0], c[1]));
                    q.add(new int[]{c[0] + d[0], c[1] + d[1]});
                }
            }
            List<int[]> back = new ArrayList<>();
            for (Long k = goal; k != null && k != Long.MIN_VALUE && prev.containsKey(k); k = prev.get(k)) back.add(0, new int[]{(int) (k >> 32), (int) (long) k});
            if (!back.isEmpty()) back.remove(back.size() - 1);
            if (!back.isEmpty() && back.get(0)[0] == x && back.get(0)[1] == z) back.remove(0);
            out.addAll(back);
            return out;
        }

        static void columnPoint(SwimPaths sp, Map<Long, int[]> cols, int x, int z, double in, int dx, int dz, Body body, double bandLo, double bandHi,
                                double frac, List<double[]> pts, List<double[]> anchors, List<Double> dwell) {
            double px = x + 0.5, pz = z + 0.5, push = Math.max(0, 0.5 - in);
            boolean w = !cols.containsKey(col(x - 1, z)), e = !cols.containsKey(col(x + 1, z));
            boolean n = !cols.containsKey(col(x, z - 1)), s = !cols.containsKey(col(x, z + 1));
            int rx = -dz, rz = dx;
            if (w && e) px += rx * push; else if (w) px -= push; else if (e) px += push;
            if (n && s) pz += rz * push; else if (n) pz -= push; else if (s) pz += push;
            int[] yr = cols.get(col(x, z));
            double lo = yr[0] + Math.max(FLOOR + body.halfHt() + 0.12, ROCK_TOP_LOW + body.halfHt() + 0.03), hi = Math.max(lo, yr[1] + WATER - body.halfHt() - 0.06);
            double y = bandY(lo, hi, bandLo, bandHi, frac);
            if (!pts.isEmpty()) { // round a step: first change height inside the column it's in
                double[] last = pts.get(pts.size() - 1);
                int[] pr = cols.get(col((int) Math.floor(last[0]), (int) Math.floor(last[2])));
                if (pr != null && (last[1] < lo || last[1] > hi)) {
                    double plo = Math.max(lo, pr[0] + Math.max(FLOOR + body.halfHt() + 0.12, ROCK_TOP_LOW + body.halfHt() + 0.03)), phi = Math.min(hi, Math.max(plo, pr[1] + WATER - body.halfHt() - 0.06));
                    double ty = Math.max(plo, Math.min(phi, last[1]));
                    double[] mid = {last[0], ty, last[2]};
                    add(pts, anchors, dwell, mid, mid.clone(), 0);
                    y = Math.max(plo, Math.min(phi, y));
                }
            }
            double fy = Math.max(lo, Math.min(hi, y));
            add(pts, anchors, dwell, new double[]{px, fy, pz}, new double[]{x + 0.5, fy, z + 0.5}, 0);
        }
    }

    // ================================================================== small helpers

    static void add(List<double[]> pts, List<double[]> anchors, List<Double> dwell, double[] p, double[] anchor, double rest) {
        pts.add(p);
        anchors.add(anchor);
        dwell.add(rest);
    }

    static double dist(double[] a, double[] b) {
        double x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2];
        return Math.sqrt(x * x + y * y + z * z);
    }

    static double angle(double[] a, double[] b) {
        double d = a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
        return Math.acos(Math.max(-1, Math.min(1, d)));
    }
}
