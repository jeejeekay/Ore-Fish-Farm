package IGoByJake.orefishfarm.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Offline check for {@link SnailPaths}: every 1/20 s of a lap, both ends of the foot stay inside the tank (over the
 * floor, off the glass, under the water), one of them or the whole foot is on a surface, and it never jumps or snaps.
 * <pre>
 *   javac -d /tmp/sp common/src/main/java/IGoByJake/orefishfarm/client/S*Paths.java tools/SnailPathsCheck.java
 *   java -cp /tmp/sp IGoByJake.orefishfarm.client.SnailPathsCheck
 * </pre>
 */
public final class SnailPathsCheck {
    public static void main(String[] args) {
        Random r = new Random(5);
        int bad = 0, loops = 0, climbs = 0;
        for (int n = 0; n < 300; n++) {
            List<SwimPaths.B> m = new ArrayList<>();
            int w = 1 + r.nextInt(3), h = 1 + r.nextInt(3), d = 1 + r.nextInt(3);
            if (n == 0) w = h = d = 1;
            for (int x = 0; x < w; x++) for (int y = 0; y < h; y++) for (int z = 0; z < d; z++) if (n < 40 || x == 0 && z == 0 || r.nextInt(4) > 0) m.add(new SwimPaths.B(x - 40, y + 60, z + 7));
            SwimPaths tank = new SwimPaths(m);
            for (double half : new double[]{0.12, 0.2, 0.22, 0.3}) for (int f = 0; f < 4; f++) {
                SnailPaths p = new SnailPaths(tank, f, r.nextInt(m.size()), half);
                loops++;
                double[] was = null;
                boolean climbed = false;
                String why = null;
                for (double t = 0; t < p.total + 1 && why == null; t += 0.05) {
                    double[] a = p.at(t);
                    climbed |= a[7] < 0.1;
                    double len = Math.sqrt(a[3] * a[3] + a[4] * a[4] + a[5] * a[5]), dot = a[3] * a[6] + a[4] * a[7] + a[5] * a[8];
                    if (Math.abs(len - 1) > 1e-6 || Math.abs(dot) > 1e-6) why = "facing " + len + " " + dot;
                    for (int e = -1; e <= 1; e++) {
                        double x = a[0] + a[3] * half * e, y = a[1] + a[4] * half * e, z = a[2] + a[5] * half * e;
                        // a hair off the surface, towards the snail
                        SwimPaths.B b = new SwimPaths.B((int) Math.floor(x + a[6] * .001), (int) Math.floor(y + a[7] * .001), (int) Math.floor(z + a[8] * .001));
                        int g = tank.maskAt(b.x(), b.y(), b.z());
                        double fx = x - b.x(), fy = y - b.y(), fz = z - b.z(), G = SwimPaths.GLASS - 1e-6;
                        if (g < 0) why = "outside";
                        else if ((g & 1) != 0 && fx < G || (g & 2) != 0 && fx > 1 - G || (g & 16) != 0 && fz < G || (g & 32) != 0 && fz > 1 - G) why = "through the glass";
                        else if ((g & 4) != 0 && fy < SwimPaths.FLOOR - 1e-6) why = "through the floor";
                        else if ((g & 8) != 0 && fy > SwimPaths.WATER + 1e-6) why = "out of the water " + fy;
                    }
                    if (was != null) {
                        double mv = Math.sqrt(sq(a[0] - was[0]) + sq(a[1] - was[1]) + sq(a[2] - was[2])), tn = a[3] * was[3] + a[4] * was[4] + a[5] * was[5], up = a[6] * was[6] + a[7] * was[7] + a[8] * was[8];
                        if (mv > 0.01) why = "jumped " + mv;
                        if (tn < 0.99 || up < 0.99) why = "snapped " + tn + " " + up;
                    }
                    was = a;
                }
                if (climbed) climbs++;
                if (why != null && bad++ < 10) System.out.println(w + "x" + h + "x" + d + " half " + half + " fish " + f + ": " + why);
            }
        }
        System.out.println(loops + " snails, " + climbs + " climb the glass, " + bad + " bad");
        if (bad > 0) System.exit(1);
    }

    private static double sq(double a) { return a * a; }
}
