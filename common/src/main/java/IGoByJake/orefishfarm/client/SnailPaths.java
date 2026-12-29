package IGoByJake.orefishfarm.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Where a crawler ({@code #orefishfarm:crawlers}: snails) goes in an aquarium: along the middle of the floor, up the
 * glass and across it, always touching the surface. Pure Java with no Minecraft types, checked offline by
 * {@code tools/SnailPathsCheck.java}.
 *
 * <p>A walk is a random route over "spots" (the middle of a floor block, the middle of a glass pane), then the
 * shortest way home, so it closes. It is made of straight crawls, turns on the spot, and bends where the floor meets
 * the glass: there the foot slides round the corner like a leaning ladder, so neither end ever pokes through.
 */
public final class SnailPaths {
    /** Blocks a second, and radians a second, at normal pace. */
    static final double SPEED = 0.045, TURN = 0.6;
    private static final double FLOOR = SwimPaths.FLOOR, GLASS = SwimPaths.GLASS, WATER = SwimPaths.WATER;
    /** Bit in a glass mask, and direction, of each side: x-, x+, z-, z+. */
    private static final int[] BIT = {0, 1, 4, 5};
    private static final int[][] DIR = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
    private static final int DOWN = 2, UP = 3, STEPS = 16;

    /** The middle of a floor block ({@code side} -1) or of one of a block's panes. */
    record Spot(SwimPaths.B b, int side) {}

    private interface Leg {
        double length();

        /** Fills {x, y, z, forward x, y, z, up x, y, z} for how far along (0..1). */
        void at(double t, double[] out);
    }

    private final List<Leg> legs = new ArrayList<>();
    private final double[] ends; // when each leg finishes, seconds at normal pace
    final double total;
    private final double offset;

    private final SwimPaths tank;
    private final double half;

    /** @param half half the snail's length; its foot's middle is what this moves */
    public SnailPaths(SwimPaths tank, int fish, int home, double half) {
        this.tank = tank;
        this.half = half;
        Random r = new Random(fish * 7919L + tank.hash * 31L + 17);
        SwimPaths.B b = tank.members.get(Math.floorMod(home, tank.members.size()));
        while (!tank.isFloor(b)) b = b.rel(0, -1, 0);
        Spot start = new Spot(b, -1);
        List<Spot> walk = new ArrayList<>(List.of(start));
        for (int i = 0; i < STEPS; i++) {
            List<Spot> next = around(walk.get(walk.size() - 1));
            if (walk.size() > 1 && next.size() > 1) next.remove(walk.get(walk.size() - 2)); // don't go straight back
            if (next.isEmpty()) break;
            walk.add(next.get(r.nextInt(next.size())));
        }
        List<Spot> back = way(walk.get(walk.size() - 1), start);
        walk.addAll(back.subList(1, back.size()));

        List<Double> time = new ArrayList<>();
        double[] facing = null, first = null;
        for (int i = 0; i + 1 < walk.size(); i++) {
            for (Leg leg : between(walk.get(i), walk.get(i + 1))) {
                double[] s = new double[9];
                leg.at(0, s);
                if (first == null) first = s;
                if (facing != null) turn(facing, s, time, r);
                add(leg, leg.length() / SPEED, time);
                facing = new double[9];
                leg.at(1, facing);
            }
        }
        if (facing != null) turn(facing, first, time, r);
        if (this.legs.isEmpty()) { // nowhere to go: turns slowly round on the spot
            double[] c = place(start);
            for (double from = 0; from < 6; from += 1.5) add(spin(new double[]{c[0], c[1], c[2], Math.cos(from * Math.PI / 3), 0, -Math.sin(from * Math.PI / 3), 0, 1, 0}, Math.PI / 2), 12, time);
        }
        this.ends = new double[time.size()];
        double t = 0;
        for (int i = 0; i < this.ends.length; i++) this.ends[i] = t += time.get(i);
        this.total = t;
        this.offset = r.nextDouble() * t;
    }

    /** Where the foot is, which way it faces and which way is up from it: {x, y, z, fx, fy, fz, ux, uy, uz}. */
    public double[] at(double seconds) {
        double t = (seconds + this.offset) % this.total;
        int i = java.util.Arrays.binarySearch(this.ends, t);
        i = Math.min(i < 0 ? -i - 1 : i + 1, this.ends.length - 1);
        double from = i == 0 ? 0 : this.ends[i - 1];
        double[] out = new double[9];
        this.legs.get(i).at(Math.max(0, Math.min(1, (t - from) / Math.max(1e-9, this.ends[i] - from))), out);
        return out;
    }

    // ------------------------------------------------------------------ spots

    private double low(SwimPaths.B b) {
        return this.tank.isFloor(b) ? FLOOR + this.half : 0.05;
    }

    private double high(SwimPaths.B b) {
        return this.tank.isGlass(b, UP) ? WATER - this.half : 0.95;
    }

    /** Whether there is a pane on this side with room for the snail to hang on. */
    private boolean pane(SwimPaths.B b, int side) {
        return this.tank.set.contains(b) && this.tank.isGlass(b, BIT[side]) && high(b) > low(b) + 0.02;
    }

    private double[] place(Spot s) {
        double x = s.b().x() + 0.5, y = s.b().y(), z = s.b().z() + 0.5;
        if (s.side() < 0) return new double[]{x, y + FLOOR, z};
        double h = Math.max(low(s.b()), Math.min(high(s.b()), 0.58));
        return new double[]{x + DIR[s.side()][0] * (0.5 - GLASS), y + h, z + DIR[s.side()][1] * (0.5 - GLASS)};
    }

    private List<Spot> around(Spot s) {
        List<Spot> out = new ArrayList<>();
        SwimPaths.B b = s.b();
        if (s.side() < 0) {
            for (int d = 0; d < 4; d++) {
                SwimPaths.B n = b.rel(DIR[d][0], 0, DIR[d][1]);
                if (this.tank.set.contains(n)) {
                    if (this.tank.isFloor(n)) out.add(new Spot(n, -1));
                } else if (pane(b, d)) out.add(new Spot(b, d));
            }
            return out;
        }
        if (this.tank.isFloor(b)) out.add(new Spot(b, -1));
        for (int dy = -1; dy <= 1; dy += 2) if (pane(b.rel(0, dy, 0), s.side())) out.add(new Spot(b.rel(0, dy, 0), s.side()));
        if (!this.tank.isFloor(b)) // sideways, above the corner rocks
            for (int d = 0; d < 4; d++) {
                if (d / 2 == s.side() / 2) continue;
                SwimPaths.B n = b.rel(DIR[d][0], 0, DIR[d][1]);
                if (pane(n, s.side()) && !this.tank.isFloor(n) && Math.abs(place(new Spot(n, s.side()))[1] - place(s)[1]) < 1e-6) out.add(new Spot(n, s.side()));
            }
        return out;
    }

    private List<Spot> way(Spot from, Spot to) {
        Map<Spot, Spot> via = new HashMap<>();
        ArrayDeque<Spot> todo = new ArrayDeque<>(List.of(from));
        via.put(from, from);
        while (!todo.isEmpty() && !via.containsKey(to)) {
            Spot s = todo.poll();
            for (Spot n : around(s)) if (via.putIfAbsent(n, s) == null) todo.add(n);
        }
        List<Spot> out = new ArrayList<>(List.of(to));
        while (!out.get(out.size() - 1).equals(from)) out.add(via.get(out.get(out.size() - 1)));
        Collections.reverse(out);
        return out;
    }

    // ------------------------------------------------------------------ legs

    private void add(Leg leg, double seconds, List<Double> time) {
        this.legs.add(leg);
        time.add(Math.max(0.05, seconds));
    }

    /** Turns on the spot from one facing to the next (same surface), stopping a while now and then. */
    private void turn(double[] from, double[] to, List<Double> time, Random r) {
        double dot = from[3] * to[3] + from[4] * to[4] + from[5] * to[5];
        if (dot > 0.9999) return;
        // about the surface's up: positive = towards up x forward
        double sx = from[7] * from[5] - from[8] * from[4], sy = from[8] * from[3] - from[6] * from[5], sz = from[6] * from[4] - from[7] * from[3];
        double angle = Math.atan2(sx * to[3] + sy * to[4] + sz * to[5], dot);
        if (r.nextInt(3) == 0) add(spin(from, 0), 4 + r.nextInt(12), time);
        add(spin(from, angle), Math.abs(angle) / TURN, time);
    }

    private static Leg spin(double[] f, double angle) {
        double sx = f[7] * f[5] - f[8] * f[4], sy = f[8] * f[3] - f[6] * f[5], sz = f[6] * f[4] - f[7] * f[3];
        return leg(0, (t, o) -> {
            double c = Math.cos(angle * t), s = Math.sin(angle * t);
            System.arraycopy(f, 0, o, 0, 9);
            o[3] = f[3] * c + sx * s;
            o[4] = f[4] * c + sy * s;
            o[5] = f[5] * c + sz * s;
        });
    }

    private interface Move { void at(double t, double[] out); }

    private static Leg leg(double length, Move move) {
        return new Leg() {
            @Override public double length() { return length; }
            @Override public void at(double t, double[] out) { move.at(t, out); }
        };
    }

    private static Leg straight(double[] a, double[] b, double ux, double uy, double uz) {
        double x = b[0] - a[0], y = b[1] - a[1], z = b[2] - a[2], len = Math.sqrt(x * x + y * y + z * z);
        return leg(len, (t, o) -> {
            o[0] = a[0] + x * t; o[1] = a[1] + y * t; o[2] = a[2] + z * t;
            o[3] = x / len; o[4] = y / len; o[5] = z / len;
            o[6] = ux; o[7] = uy; o[8] = uz;
        });
    }

    private List<Leg> between(Spot a, Spot b) {
        double[] p = place(a), q = place(b);
        if (a.side() < 0 && b.side() < 0) return List.of(straight(p, q, 0, 1, 0));
        if (a.side() == b.side()) return List.of(straight(p, q, -DIR[a.side()][0], 0, -DIR[a.side()][1]));
        boolean up = a.side() < 0;
        int side = up ? b.side() : a.side();
        double[] floor = up ? p : q, wall = up ? q : p;
        int dx = DIR[side][0], dz = DIR[side][1];
        double y = floor[1], r = this.half;
        double[] foot = {wall[0] - dx * r, y, wall[2] - dz * r}, top = {wall[0], y + r, wall[2]};
        List<Leg> out = new ArrayList<>();
        // the bend: a ladder of half-length r leaning in the corner, its middle on a circle round the corner
        Leg bend = leg(r * Math.PI / 2, (t, o) -> {
            double w = (up ? t : 1 - t) * Math.PI / 2, c = Math.cos(w), s = Math.sin(w), way = up ? 1 : -1;
            o[0] = wall[0] - dx * r * c; o[1] = y + r * s; o[2] = wall[2] - dz * r * c;
            o[3] = way * dx * c; o[4] = way * s; o[5] = way * dz * c;
            o[6] = -dx * s; o[7] = c; o[8] = -dz * s;
        });
        Leg flat = straight(up ? floor : foot, up ? foot : floor, 0, 1, 0), climb = straight(up ? top : wall, up ? wall : top, -dx, 0, -dz);
        if (up) { out.add(flat); out.add(bend); }
        if (Math.abs(wall[1] - top[1]) > 1e-3) out.add(climb);
        if (!up) { out.add(bend); out.add(flat); }
        return out;
    }
}
