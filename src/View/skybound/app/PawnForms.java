package View.skybound.app;

import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import javafx.scene.shape.TriangleMesh;

/** The shapes of the later pawn sets: an ice column with shards and icicles, a night globe in a tilted ring, broken
 * stone round a glowing core, and a carved trunk under leaves. Every corner carries a tone, from 0 to {@link
 * #TONES} - 1: a place on the colour ramp of the set in {@link PawnSkin}. The front, where a medallion may sit,
 * stays calm. */
final class PawnForms {

    /** Steps of a colour ramp. */
    static final int TONES = 16;
    /** The direction of the front, towards the viewer. */
    private static final double FRONT = -Math.PI / 2;
    private static final int LAST = TONES - 1;

    private final TriangleMesh mesh = new TriangleMesh();
    private final Random chance = new Random(7);

    private PawnForms() {
        for (int i = 0; i < TONES; i++) {
            mesh.getTexCoords().addAll((i + 0.5f) / TONES, 0.5f);
        }
    }

    // ---- the four bodies, and the sides of the same on a round piece -----------------------------------------------

    static TriangleMesh ice() {
        PawnForms f = new PawnForms();
        f.column(6, 0.12, new double[][]{{0.86, 0.24, 1}, {0.70, 0.62, 5}, {0.60, 1.34, 8}});
        f.column(6, 0.12, new double[][]{{0.60, 1.30, 11}, {0.80, 1.36, 13}, {0.76, 1.46, 12}, {0.40, 1.56, 10}});
        for (int i = 0; i < 12; i++) {
            double a = FRONT + Math.PI * i / 6;
            double drop = away(a) < 0.6 ? 0.10 : i % 2 == 0 ? 0.42 : 0.24;
            f.spike(a, 0.71, 1.37, 0.085, 0.72, 1.37 - drop, 13, 11);
        }
        double[][] shards = {{0.80, 0.90, 0.60}, {1.25, 0.90, 0.95}, {1.75, 0.98, 1.22}, {2.25, 0.92, 0.88},
            {2.75, 0.84, 1.08}};
        for (double[] s : shards) {
            f.shard(FRONT + s[0], s[1], s[2]);
            f.shard(FRONT - s[0] - 0.12, s[1], s[2] * 0.92);
        }
        return f.mesh;
    }

    static TriangleMesh roundIce(double height) {
        PawnForms f = new PawnForms();
        f.column(12, 0.07, new double[][]{{0.98, 0, 1}, {0.95, height * 0.75, 7}});
        f.column(12, 0.07, new double[][]{{0.95, height * 0.7, 13}, {1.02, height * 0.8, 15}, {0.97, height, 15}});
        for (int i = 0; i < 24; i++) {
            f.spike(2 * Math.PI * i / 24, 0.99, height * 0.82, 0.06, 1.0, height * (i % 2 == 0 ? 0.25 : 0.5), 14, 11);
        }
        return f.mesh;
    }

    static TriangleMesh globe() {
        PawnForms f = new PawnForms();
        double middle = 0.96;
        double r = 0.65;
        int steps = 14;
        double[][] rings = new double[steps + 4][];
        rings[0] = new double[]{0.98, 0.26, 4};
        rings[1] = new double[]{0.80, 0.42, 2};
        rings[2] = new double[]{0.55, 0.48, 0};
        for (int i = 0; i <= steps; i++) {
            double a = Math.toRadians(-52 + 114. * i / steps);
            rings[i + 3] = new double[]{r * Math.cos(a), middle + r * Math.sin(a), Math.round(11 - 11. * i / steps)};
        }
        f.lathe(36, rings, a -> 0);
        for (int i = 0; i < 26; i++) {
            double a = FRONT + i * 2.39996; // the golden angle spreads them evenly
            double up = -0.55 + 1.35 * ((i * 7 + 3) % 26) / 25.;
            double size = i % 3 == 0 ? 0.17 : 0.10;
            if (away(a) > 0.62 || up > 0.72) {
                f.star(a, r * Math.cos(up), middle + r * Math.sin(up), up, size);
            }
        }
        for (int i = 0; i < 11; i++) { // and some on the slope of the foot
            f.star(FRONT + 0.3 + 2 * Math.PI * i / 11, 0.80 - 0.07 * (i % 2), 0.42 + 0.02 * (i % 2), 0.95,
                    i % 2 == 0 ? 0.13 : 0.08);
        }
        f.orbit(1.04, 1.15, middle, 0.40);
        f.planet(FRONT + 1.15, 1.10, middle - 0.40 * Math.cos(1.15), 0.12);
        f.planet(FRONT - 2.3, 1.10, middle - 0.40 * Math.cos(2.3), 0.09);
        return f.mesh;
    }

    static TriangleMesh roundGlobe(double height) {
        PawnForms f = new PawnForms();
        f.lathe(40, new double[][]{{0.97, 0, 9}, {0.97, height * 0.5, 5}, {0.97, height, 1}}, a -> 0);
        for (int i = 0; i < 28; i++) {
            double a = i * 2.39996;
            f.star(a, 0.97, height * (0.22 + 0.6 * ((i * 11) % 28) / 27.), 0, i % 3 == 0 ? 0.11 : 0.065);
        }
        return f.mesh;
    }

    static TriangleMesh stone() {
        PawnForms f = new PawnForms();
        f.lathe(28, new double[][]{{0.96, 0.26, 15}, {0.78, 0.46, 14}, {0.61, 0.80, 12}, {0.55, 1.15, 12},
            {0.62, 1.40, 14}, {0.42, 1.53, 15}}, a -> 0);
        double[][] rows = {{0.24, 1.06}, {0.60, 0.76}, {0.98, 0.66}, {1.34, 0.69}};
        for (int row = 0; row + 1 < rows.length; row++) {
            f.plates(7, row % 2 == 0 ? 0.5 : 0, rows[row], rows[row + 1], row == 1 ? 0.03 : 0.07);
        }
        for (int i = 0; i < 9; i++) {
            double a = FRONT + 2 * Math.PI * (i + 0.5) / 9;
            boolean side = Math.abs(Math.cos(a)) > 0.7;
            f.tongue(a, side ? 1.16 : 0.98, side ? 1.68 : 1.60);
        }
        return f.mesh;
    }

    static TriangleMesh roundStone(double height) {
        PawnForms f = new PawnForms();
        f.lathe(40, new double[][]{{0.95, 0, 15}, {0.95, height * 0.5, 12}, {0.95, height, 14}}, a -> 0);
        f.plates(11, 0, new double[]{0, 0.98}, new double[]{height * 0.52, 0.98}, 0.05);
        f.plates(11, 0.5, new double[]{height * 0.52, 0.98}, new double[]{height, 0.98}, 0.05);
        return f.mesh;
    }

    static TriangleMesh trunk() {
        PawnForms f = new PawnForms();
        f.lathe(72, new double[][]{{0.99, 0.25, 1}, {0.84, 0.36, 2}, {0.68, 0.54, 3}, {0.60, 0.80, 4},
            {0.56, 1.10, 3}, {0.52, 1.35, 2}, {0.44, 1.53, 1}}, a -> flute(a, 12));
        for (int layer = 0; layer < 2; layer++) {
            for (int i = 0; i < 7; i++) {
                double a = FRONT + 2 * Math.PI * (i + 0.5 * layer) / 7;
                double far = away(a);
                if (far > 0.7) {
                    f.leaf(a, new double[]{0.40, 1.50 - 0.16 * layer}, new double[]{0.84, 1.58 - 0.26 * layer},
                            new double[]{1.25, 1.20 - 0.34 * layer}, 0.36, 10 + (i + layer) % 3);
                }
            }
        }
        return f.mesh;
    }

    static TriangleMesh roundTrunk(double height) {
        PawnForms f = new PawnForms();
        f.lathe(96, new double[][]{{0.96, 0, 2}, {0.96, height, 4}}, a -> flute(a, 24));
        for (int i = 0; i < 12; i++) {
            f.leaf(2 * Math.PI * i / 12, new double[]{0.96, height * 0.98}, new double[]{1.06, height * 0.62},
                    new double[]{1.04, height * 0.08}, 0.19, 10 + i % 3);
        }
        return f.mesh;
    }

    /** The grooves of carved wood: from -1 in a groove to 1 on a ridge. */
    private static double flute(double angle, int count) {
        double wave = Math.cos((angle - FRONT) * count);
        return wave * Math.abs(wave) * 0.4 + wave * 0.6;
    }

    /** How far a direction is turned from the front, 0 to pi. */
    private static double away(double angle) {
        return Math.abs(Math.IEEEremainder(angle - FRONT, 2 * Math.PI));
    }

    // ---- parts ---------------------------------------------------------------------------------------------------

    /** A smooth turned shape. Rings are radius, height and tone; {@code wave} makes grooves and their shade. */
    private void lathe(int around, double[][] rings, DoubleUnaryOperator wave) {
        int first = size();
        int[] tones = new int[around * rings.length];
        for (int r = 0; r < rings.length; r++) {
            for (int i = 0; i < around; i++) {
                double a = FRONT + 2 * Math.PI * i / around;
                double w = wave.applyAsDouble(a);
                point(a, rings[r][0] * (1 + 0.028 * w), rings[r][1], 0);
                tones[r * around + i] = tone(rings[r][2] + 2.4 * w);
            }
        }
        for (int r = 0; r + 1 < rings.length; r++) {
            for (int i = 0; i < around; i++) {
                int a = r * around + i;
                int b = r * around + (i + 1) % around;
                smooth(first, tones, a, b, b + around);
                smooth(first, tones, a, b + around, a + around);
            }
        }
    }

    private void smooth(int first, int[] tones, int a, int b, int c) {
        mesh.getFaces().addAll(first + a, tones[a], first + b, tones[b], first + c, tones[c]);
        mesh.getFaceSmoothingGroups().addAll(1);
    }

    /** A many-sided column with one flat side to the front. Its corners are cut off, and the cuts are pale. */
    private void column(int sides, double cut, double[][] rings) {
        int first = size();
        int around = sides * 2;
        for (double[] ring : rings) {
            for (int i = 0; i < sides; i++) {
                double corner = FRONT + 2 * Math.PI * (i + 0.5) / sides;
                point(corner - cut, ring[0], ring[1], 0);
                point(corner + cut, ring[0], ring[1], 0);
            }
        }
        for (int r = 0; r + 1 < rings.length; r++) {
            for (int i = 0; i < around; i++) {
                int a = first + r * around + i;
                int b = first + r * around + (i + 1) % around;
                int low = i % 2 == 0 ? 13 : (int) rings[r][2];
                int high = i % 2 == 0 ? 15 : (int) rings[r + 1][2];
                flat(a, low, b, low, b + around, high);
                flat(a, low, b + around, high, a + around, high);
            }
        }
    }

    /** A thin four-sided point from a place near the axis to its tip, both given as radius and height. */
    private void spike(double angle, double r, double y, double half, double tipR, double tipY, int from, int to) {
        int first = size();
        point(angle, r - half, y, 0);
        point(angle, r, y, half);
        point(angle, r + half, y, 0);
        point(angle, r, y, -half);
        point(angle, tipR, tipY, 0);
        double[] middle = middle(first, 5);
        for (int i = 0; i < 4; i++) {
            outward(middle, first + i, from, first + (i + 1) % 4, from, first + 4, to);
        }
    }

    /** An ice crystal growing out of the foot: straight sides, then a cut, pale point. */
    private void shard(double angle, double r, double tall) {
        int first = size();
        double half = 0.10 + 0.04 * tall;
        double lean = 0.14 * tall;
        double shoulder = 0.24 + (tall - 0.24) * 0.62;
        double[][] rings = {{r, 0.20}, {r + lean * 0.6, shoulder}};
        for (double[] ring : rings) {
            point(angle, ring[0] - half, ring[1], 0);
            point(angle, ring[0], ring[1], half);
            point(angle, ring[0] + half, ring[1], 0);
            point(angle, ring[0], ring[1], -half);
        }
        point(angle, r + lean, tall, 0);
        double[] middle = middle(first, 9);
        for (int i = 0; i < 4; i++) {
            int a = first + i;
            int b = first + (i + 1) % 4;
            int shade = i % 2 == 0 ? 2 : 0;
            outward(middle, a, 3 + shade, b, 3 + shade, b + 4, 9 + shade);
            outward(middle, a, 3 + shade, b + 4, 9 + shade, a + 4, 9 + shade);
            outward(middle, a + 4, 13 + shade, b + 4, 13 + shade, first + 8, LAST);
        }
    }

    /** A four-pointed star just above a surface that looks {@code up} by this angle at the radius and height. */
    private void star(double angle, double r, double y, double up, double size) {
        int first = size();
        for (int i = 0; i <= 8; i++) {
            double reach = i == 8 ? 0 : i % 2 == 0 ? size : size * 0.36;
            double aside = reach * Math.sin(Math.PI * i / 4);
            double rise = reach * Math.cos(Math.PI * i / 4);
            double off = i == 8 ? 0.035 : 0.015;
            point(angle, r + off * Math.cos(up) - rise * Math.sin(up), y + off * Math.sin(up) + rise * Math.cos(up),
                    aside);
        }
        double[] inside = at(first + 8);
        inside[0] -= 0.2 * Math.cos(up) * Math.cos(angle);
        inside[1] += 0.2 * Math.sin(up);
        inside[2] -= 0.2 * Math.cos(up) * Math.sin(angle);
        for (int i = 0; i < 8; i++) {
            outward(inside, first + i, LAST, first + (i + 1) % 8, LAST, first + 8, LAST);
        }
    }

    /** A band round the globe, low in front and high behind. */
    private void orbit(double inner, double outer, double middle, double rise) {
        int around = 48;
        int first = size();
        for (int i = 0; i < around; i++) {
            double a = FRONT + 2 * Math.PI * i / around;
            double y = middle - rise * Math.cos(a - FRONT);
            point(a, inner, y, 0);
            point(a, (inner + outer) / 2, y + 0.035, 0);
            point(a, outer, y, 0);
            point(a, (inner + outer) / 2, y - 0.035, 0);
        }
        for (int i = 0; i < around; i++) {
            for (int k = 0; k < 4; k++) {
                int a = first + 4 * i + k;
                int b = first + 4 * i + (k + 1) % 4;
                int c = first + 4 * ((i + 1) % around) + k;
                int d = first + 4 * ((i + 1) % around) + (k + 1) % 4;
                int tone = k < 2 ? 13 : 12;
                flat(a, tone, b, tone, d, tone);
                flat(a, tone, d, tone, c, tone);
            }
        }
    }

    private void planet(double angle, double r, double y, double size) {
        int first = size();
        point(angle, r, y + size, 0);
        for (int i = 0; i < 6; i++) {
            point(angle, r + size * Math.cos(Math.PI * i / 3), y, size * Math.sin(Math.PI * i / 3));
        }
        point(angle, r, y - size, 0);
        double[] middle = middle(first, 8);
        for (int i = 0; i < 6; i++) {
            int a = first + 1 + i;
            int b = first + 1 + (i + 1) % 6;
            outward(middle, a, 14, b, 14, first, 14);
            outward(middle, a, 13, b, 13, first + 7, 13);
        }
    }

    /** A row of broken stone plates with gaps between them; {@code low} and {@code high} are height and radius. */
    private void plates(int count, double turn, double[] low, double[] high, double rough) {
        double wide = 2 * Math.PI / count;
        for (int i = 0; i < count; i++) {
            double a = FRONT + (i + turn) * wide;
            int first = size();
            double[][] corners = {{-1, 0}, {1, 0}, {1, 1}, {-1, 1}};
            for (int depth = 0; depth < 2; depth++) {
                Random same = new Random(31L * i + (long) (100 * low[0]));
                for (double[] c : corners) {
                    double y = low[0] + (high[0] - low[0]) * (0.5 + (c[1] - 0.5) * 0.86)
                            + (same.nextDouble() - 0.5) * rough;
                    double r = low[1] + (high[1] - low[1]) * (y - low[0]) / (high[0] - low[0]) - 0.05;
                    double side = c[0] * wide * (0.42 + (same.nextDouble() - 0.5) * rough);
                    point(a + side * (depth == 0 ? 1 : 0.86), r + (depth == 0 ? -0.10 : 0.05), y, 0);
                }
            }
            double y = (low[0] + high[0]) / 2;
            point(a, (low[1] + high[1]) / 2 + 0.05 + rough * 0.6, y, 0);
            double[] middle = middle(first, 9);
            int shade = chance.nextInt(3);
            for (int k = 0; k < 4; k++) {
                int b = first + k;
                int c = first + (k + 1) % 4;
                outward(middle, b, 1, c, 1, c + 4, 2);
                outward(middle, b, 1, c + 4, 2, b + 4, 2);
                int face = Math.min(6, 2 + shade + (k == 2 ? 2 : k == 0 ? 0 : 1));
                outward(middle, b + 4, face, c + 4, face, first + 8, face);
            }
        }
    }

    /** A tongue of stone on the upper rim, bent outwards, glowing on the inside. */
    private void tongue(double angle, double tipR, double tipY) {
        int first = size();
        point(angle, 0.56, 1.24, -0.20);
        point(angle, 0.56, 1.24, 0.20);
        point(angle, 0.80, 1.40, -0.13);
        point(angle, 0.80, 1.40, 0.13);
        point(angle, tipR, tipY, 0);
        point(angle, 0.80, 1.31, 0); // the back of the stone
        point(angle, 0.60, 1.10, 0);
        flat(first, 12, first + 2, 13, first + 1, 12);
        flat(first + 1, 12, first + 2, 13, first + 3, 13);
        flat(first + 2, 13, first + 4, 15, first + 3, 13);
        flat(first + 1, 3, first + 3, 4, first + 5, 4);
        flat(first + 1, 3, first + 5, 4, first + 6, 3);
        flat(first + 3, 4, first + 4, 6, first + 5, 4);
        flat(first, 2, first + 5, 3, first + 2, 3);
        flat(first, 2, first + 6, 2, first + 5, 3);
        flat(first + 2, 3, first + 5, 3, first + 4, 6);
    }

    /** A leaf folded along its rib: root, widest place and tip as radius and height, seen from both sides. */
    private void leaf(double angle, double[] root, double[] mid, double[] tip, double half, int tone) {
        int first = size();
        double[] low = {(root[0] + mid[0]) / 2, (root[1] + mid[1]) / 2};
        double[] high = {(mid[0] + tip[0]) / 2, (mid[1] + tip[1]) / 2 + 0.03};
        point(angle, root[0], root[1], 0);
        point(angle, low[0], low[1], -half * 0.75);
        point(angle, low[0], low[1], half * 0.75);
        point(angle, mid[0], mid[1], -half);
        point(angle, mid[0], mid[1], half);
        point(angle, high[0], high[1], -half * 0.66);
        point(angle, high[0], high[1], half * 0.66);
        point(angle, tip[0], tip[1], 0);
        point(angle, low[0], low[1] - 0.05, 0);
        point(angle, mid[0], mid[1] - 0.06, 0);
        point(angle, high[0], high[1] - 0.04, 0);
        int[][] left = {{0, 1, 8}, {1, 3, 9}, {1, 9, 8}, {3, 5, 10}, {3, 10, 9}, {5, 7, 10}};
        for (int[] t : left) {
            both(first, t, tone + 2);
            int[] right = new int[3];
            for (int i = 0; i < 3; i++) {
                right[i] = t[i] == 0 || t[i] >= 7 ? t[i] : t[i] + 1;
            }
            both(first, right, tone);
        }
    }

    private void both(int first, int[] t, int tone) {
        // the rib is darker than the edge of the leaf
        int a = t[0] >= 8 ? tone - 3 : tone;
        int b = t[1] >= 8 ? tone - 3 : tone;
        int c = t[2] >= 8 ? tone - 3 : tone;
        flat(first + t[0], a, first + t[1], b, first + t[2], c);
        flat(first + t[0], a, first + t[2], c, first + t[1], b);
    }

    // ---- corners and faces ---------------------------------------------------------------------------------------

    private static int tone(double t) {
        return (int) Math.max(0, Math.min(LAST, Math.round(t)));
    }

    private int size() {
        return mesh.getPoints().size() / 3;
    }

    private void point(double angle, double r, double y, double aside) {
        PawnSkin.point(mesh, angle, r, y, aside);
    }

    /** A face with its own flat light. */
    private void flat(int a, int toneA, int b, int toneB, int c, int toneC) {
        mesh.getFaces().addAll(a, toneA, b, toneB, c, toneC);
        mesh.getFaceSmoothingGroups().addAll(0);
    }

    /** The same, turned so that it looks away from {@code middle}. */
    private void outward(double[] middle, int a, int toneA, int b, int toneB, int c, int toneC) {
        double[] p = at(a);
        double[] q = at(b);
        double[] r = at(c);
        double[] u = {q[0] - p[0], q[1] - p[1], q[2] - p[2]};
        double[] v = {r[0] - p[0], r[1] - p[1], r[2] - p[2]};
        double out = (u[1] * v[2] - u[2] * v[1]) * (p[0] - middle[0]) + (u[2] * v[0] - u[0] * v[2]) * (p[1] - middle[1])
                + (u[0] * v[1] - u[1] * v[0]) * (p[2] - middle[2]);
        if (out >= 0) {
            flat(a, toneA, b, toneB, c, toneC);
        } else {
            flat(a, toneA, c, toneC, b, toneB);
        }
    }

    private double[] at(int i) {
        return new double[]{mesh.getPoints().get(3 * i), mesh.getPoints().get(3 * i + 1),
            mesh.getPoints().get(3 * i + 2)};
    }

    private double[] middle(int first, int count) {
        double[] sum = new double[3];
        for (int i = first; i < first + count; i++) {
            double[] p = at(i);
            for (int k = 0; k < 3; k++) {
                sum[k] += p[k] / count;
            }
        }
        return sum;
    }
}
